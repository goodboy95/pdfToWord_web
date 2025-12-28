package com.seekerhut.pdf2word.service;

import com.seekerhut.pdf2word.config.Pdf2WordProperties;
import com.seekerhut.pdf2word.exception.ApiException;
import org.springframework.stereotype.Service;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;
import java.util.Iterator;

@Service
public class GeminiXmlService {
    private final GeminiClient geminiClient;
    private final Pdf2WordProperties properties;

    public GeminiXmlService(GeminiClient geminiClient, Pdf2WordProperties properties) {
        this.geminiClient = geminiClient;
        this.properties = properties;
    }

    public String generatePageXml(BufferedImage image) throws IOException {
        String base64 = encode(image);
        String prompt = resolvePrompt();
        Pdf2WordProperties.Gemini gemini = properties.getGemini();
        String imageModel = gemini.getImageModel();
        String defaultModel = gemini.getModel();
        String primaryModel = isFilled(imageModel) ? imageModel : null;
        String secondaryModel = null;
        if (primaryModel != null && isFilled(defaultModel) && !defaultModel.equals(primaryModel)) {
            secondaryModel = defaultModel;
        }

        ApiException lastException = null;
        try {
            String result = geminiClient.request(prompt, base64, primaryModel);
            if (result != null && !result.isBlank()) {
                return result;
            }
        } catch (ApiException ex) {
            lastException = ex;
        }

        if (secondaryModel != null) {
            try {
                String result = geminiClient.request(prompt, base64, secondaryModel);
                if (result != null && !result.isBlank()) {
                    return result;
                }
            } catch (ApiException ex) {
                lastException = ex;
            }
        }

        if (lastException != null) {
            throw lastException;
        }
        throw new ApiException("E_XML_EMPTY", "XML结果为空");
    }

    private String resolvePrompt() {
        Pdf2WordProperties.Processing.Xml xml = properties.getProcessing().getXml();
        if (xml != null && xml.getPrompt() != null && !xml.getPrompt().isBlank()) {
            return xml.getPrompt();
        }
        return """
                你是 WordprocessingML 排版引擎。请根据提供的单页扫描图生成 Word XML 片段。
                要求：
                1) 仅输出 XML 片段（允许顶级节点：w:p、w:tbl、w:sdt、w:bookmarkStart、w:bookmarkEnd）。
                2) 不要输出 w:document、w:body、w:sectPr、页眉页脚、批注、脚注等结构。
                3) 逐行识别文字，保持段落、对齐、缩进、编号、标题层级尽量接近原图。
                4) 换行用 w:br；新段落用 w:p；表格必须包含 w:tblGrid 与合并单元格信息。
                5) 图片不输出，遇到图片用一个段落文本 [IMAGE] 代替。
                6) 不要添加解释、注释、markdown、代码围栏。
                """.trim();
    }

    private String encode(BufferedImage image) throws IOException {
        int width = image.getWidth();
        int height = image.getHeight();
        BufferedImage rgbImage = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        int[] pixels = image.getRGB(0, 0, width, height, null, 0, width);
        rgbImage.setRGB(0, 0, width, height, pixels, 0, width);
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpeg");
        if (!writers.hasNext()) {
            ImageIO.write(rgbImage, "jpeg", outputStream);
            return Base64.getEncoder().encodeToString(outputStream.toByteArray());
        }
        ImageWriter writer = writers.next();
        try (ImageOutputStream ios = ImageIO.createImageOutputStream(outputStream)) {
            writer.setOutput(ios);
            ImageWriteParam param = writer.getDefaultWriteParam();
            if (param.canWriteCompressed()) {
                param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                param.setCompressionQuality(0.9f);
            }
            writer.write(null, new IIOImage(rgbImage, null, null), param);
        } finally {
            writer.dispose();
        }
        return Base64.getEncoder().encodeToString(outputStream.toByteArray());
    }

    private boolean isFilled(String value) {
        return value != null && !value.isBlank();
    }
}
