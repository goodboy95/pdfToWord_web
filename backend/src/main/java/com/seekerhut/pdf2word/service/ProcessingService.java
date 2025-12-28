package com.seekerhut.pdf2word.service;

import com.seekerhut.pdf2word.config.Pdf2WordProperties;
import com.seekerhut.pdf2word.exception.ApiException;
import com.seekerhut.pdf2word.model.Job;
import com.seekerhut.pdf2word.model.JobStatus;
import com.seekerhut.pdf2word.util.PageRangeParser;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

@Service
public class ProcessingService {
    private final PdfService pdfService;
    private final GeminiXmlService geminiXmlService;
    private final GeminiOcrService geminiOcrService;
    private final XmlFragmentService xmlFragmentService;
    private final DocxService docxService;
    private final StorageService storageService;
    private final JobStore jobStore;
    private final SseService sseService;
    private final Pdf2WordProperties properties;
    private final JobLogService jobLogService;

    public ProcessingService(PdfService pdfService,
                             GeminiXmlService geminiXmlService,
                             GeminiOcrService geminiOcrService,
                             XmlFragmentService xmlFragmentService,
                             DocxService docxService,
                             StorageService storageService,
                             JobStore jobStore,
                             SseService sseService,
                             Pdf2WordProperties properties,
                             JobLogService jobLogService) {
        this.pdfService = pdfService;
        this.geminiXmlService = geminiXmlService;
        this.geminiOcrService = geminiOcrService;
        this.xmlFragmentService = xmlFragmentService;
        this.docxService = docxService;
        this.storageService = storageService;
        this.jobStore = jobStore;
        this.sseService = sseService;
        this.properties = properties;
        this.jobLogService = jobLogService;
    }

    public void process(String jobId, AtomicBoolean cancelFlag) throws Exception {
        Job job = jobStore.get(jobId).orElseThrow(() -> new ApiException("E_JOB_NOT_FOUND", "任务不存在"));
        Path pdfPath = storageService.getUploadsDir().resolve(jobId + ".pdf");
        if (!Files.exists(pdfPath)) {
            throw new ApiException("E_UPLOAD_MISSING", "源文件不存在");
        }
        job.setStage("render");
        jobStore.update(job);
        sseService.emit(job);
        jobLogService.append(jobId, "INFO", "开始渲染 PDF。");

        try (PDDocument document = PDDocument.load(pdfPath.toFile())) {
            int totalPages = document.getNumberOfPages();
            job.setPageCount(totalPages);
            List<Integer> pageIndexes = PageRangeParser.parse(job.getPageRange(), totalPages);
            if (pageIndexes.isEmpty()) {
                throw new ApiException("E_PAGE_RANGE", "页码范围为空");
            }
            jobLogService.append(jobId, "INFO", "总页数=" + totalPages + "，处理页数=" + pageIndexes.size() + "。");

            int previewLimit = properties.getProcessing().getMaxPreviewPages();
            List<Integer> previewPages = new ArrayList<>();
            Path previewDir = storageService.getPreviewsDir().resolve(jobId);
            Files.createDirectories(previewDir);

            List<DocxPage> xmlPages = new ArrayList<>();
            int processed = 0;
            boolean storeFragments = properties.getProcessing().getXml().isStoreFragments();
            Path xmlDir = null;
            if (storeFragments) {
                xmlDir = storageService.getXmlDir().resolve(jobId);
                Files.createDirectories(xmlDir);
            }

            for (int index : pageIndexes) {
                if (cancelFlag.get()) {
                    job.setStatus(JobStatus.CANCELED);
                    job.setStage("canceled");
                    jobStore.update(job);
                    sseService.emit(job);
                    jobLogService.append(jobId, "WARN", "任务处理中断，已取消。");
                    return;
                }
                int dpi = properties.getProcessing().getDpi();
                BufferedImage image = pdfService.renderPage(document, index, dpi);
                if (previewPages.size() < previewLimit) {
                    int pageNo = index + 1;
                    Path previewPath = previewDir.resolve("page-" + pageNo + ".png");
                    ImageIO.write(image, "png", previewPath.toFile());
                    previewPages.add(pageNo);
                }

                job.setStage("xml");
                jobStore.update(job);
                sseService.emit(job);
                jobLogService.append(jobId, "INFO", "开始生成 XML 第 " + (index + 1) + " 页。");

                XmlFragment fragment;
                try {
                    String rawXml = geminiXmlService.generatePageXml(image);
                    fragment = xmlFragmentService.sanitize(rawXml);
                    if (!fragment.getWarnings().isEmpty()) {
                        jobLogService.append(jobId, "WARN", "XML 片段已清洗或包含不支持节点，第 " + (index + 1) + " 页。");
                    }
                } catch (ApiException ex) {
                    fragment = fallbackXml(document, image, index, jobId);
                    jobLogService.append(jobId, "WARN", "XML 生成失败，尝试 OCR/文本降级，第 " + (index + 1) + " 页。");
                } catch (Exception ex) {
                    fragment = fallbackXml(document, image, index, jobId);
                    jobLogService.append(jobId, "WARN", "XML 生成失败，尝试 OCR/文本降级，第 " + (index + 1) + " 页。");
                }
                if (storeFragments) {
                    saveXmlFragment(xmlDir, index + 1, fragment.getXml());
                }
                PDPage page = document.getPage(index);
                double[] size = resolvePageSize(page);
                xmlPages.add(new DocxPage(fragment, size[0], size[1]));

                processed++;
                job.setProcessedPages(processed);
                job.setProgress((int) Math.round(processed * 100.0 / pageIndexes.size()));
                jobStore.update(job);
                sseService.emit(job);
                jobLogService.append(jobId, "INFO", "完成第 " + (index + 1) + " 页，进度 " + job.getProgress() + "%。");
            }

            job.setPreviewPages(previewPages);
            jobStore.update(job);

            job.setStage("assemble");
            jobStore.update(job);
            sseService.emit(job);
            jobLogService.append(jobId, "INFO", "开始组装 Word。");

            Path outputPath = storageService.getOutputsDir().resolve(jobId + ".docx");
            docxService.writeDocx(xmlPages, outputPath.toFile());

            job.setOutputPath(outputPath.toString());
            job.setStatus(JobStatus.COMPLETED);
            job.setStage("completed");
            job.setProgress(100);
            jobStore.update(job);
            sseService.emit(job);
            jobLogService.append(jobId, "INFO", "Word 生成完成。");
        }
    }

    private XmlFragment fallbackXml(PDDocument document, BufferedImage image, int pageIndex, String jobId) throws IOException {
        try {
            jobLogService.append(jobId, "WARN", "尝试 OCR 识别，生成简化 XML。");
            return xmlFragmentService.fromOcrPage(geminiOcrService.ocrPage(image));
        } catch (Exception ex) {
            jobLogService.append(jobId, "WARN", "OCR 失败，降级为 PDF 文本抽取。");
            String text = pdfService.extractText(document, pageIndex);
            if (text == null || text.trim().isEmpty()) {
                jobLogService.append(jobId, "WARN", "PDF 文本抽取为空，生成空白页 XML。");
            }
            return xmlFragmentService.fromPlainText(text);
        }
    }

    private void saveXmlFragment(Path xmlDir, int pageNo, String xml) {
        try {
            Files.writeString(xmlDir.resolve("page-" + pageNo + ".xml"), xml, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            // 保持主流程继续
        }
    }

    private double[] resolvePageSize(PDPage page) {
        PDRectangle mediaBox = page.getMediaBox();
        double width = mediaBox == null ? 0 : mediaBox.getWidth();
        double height = mediaBox == null ? 0 : mediaBox.getHeight();
        int rotation = page.getRotation();
        if (rotation == 90 || rotation == 270) {
            double tmp = width;
            width = height;
            height = tmp;
        }
        if (width <= 0 || height <= 0) {
            width = 595.3;
            height = 841.9;
        }
        return new double[]{width, height};
    }
}
