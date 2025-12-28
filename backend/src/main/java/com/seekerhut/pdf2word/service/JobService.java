package com.seekerhut.pdf2word.service;

import com.seekerhut.pdf2word.exception.ApiException;
import com.seekerhut.pdf2word.model.Job;
import com.seekerhut.pdf2word.model.JobStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class JobService {
    private final StorageService storageService;
    private final JobStore jobStore;
    private final JobQueueService jobQueueService;
    private final SseService sseService;
    private final JobLogService jobLogService;

    public JobService(StorageService storageService,
                      JobStore jobStore,
                      JobQueueService jobQueueService,
                      SseService sseService,
                      JobLogService jobLogService) {
        this.storageService = storageService;
        this.jobStore = jobStore;
        this.jobQueueService = jobQueueService;
        this.sseService = sseService;
        this.jobLogService = jobLogService;
    }

    public Job createJob(MultipartFile file, String pageRange) {
        if (file == null || file.isEmpty()) {
            throw new ApiException("E_UPLOAD_EMPTY", "未上传文件");
        }
        String id = UUID.randomUUID().toString();
        Path uploadPath = storageService.getUploadsDir().resolve(id + ".pdf");
        try {
            Files.copy(file.getInputStream(), uploadPath);
        } catch (IOException ex) {
            throw new ApiException("E_UPLOAD_SAVE", "保存文件失败");
        }
        Job job = new Job();
        job.setId(id);
        job.setFilename(file.getOriginalFilename());
        job.setPageRange(pageRange);
        job.setStatus(JobStatus.QUEUED);
        job.setStage("queued");
        job.setProgress(0);
        job.setCreatedAt(Instant.now());
        job.setUpdatedAt(Instant.now());
        jobStore.create(job);
        sseService.emit(job);
        jobLogService.append(id, "INFO", "任务已创建，等待处理。文件名=" + job.getFilename());
        jobQueueService.enqueue(id);
        return job;
    }

    public List<Job> list(int page, int size) {
        return jobStore.list(page, size);
    }

    public long count() {
        return jobStore.count();
    }

    public Job get(String id) {
        return jobStore.get(id).orElseThrow(() -> new ApiException("E_JOB_NOT_FOUND", "任务不存在"));
    }

    public void cancel(String id) {
        jobQueueService.cancel(id);
    }

    public void delete(String id) {
        Job job = jobStore.get(id).orElseThrow(() -> new ApiException("E_JOB_NOT_FOUND", "任务不存在"));
        jobStore.delete(id);
        jobLogService.delete(id);
        deleteIfExists(storageService.getUploadsDir().resolve(id + ".pdf"));
        deleteIfExists(storageService.getOutputsDir().resolve(id + ".docx"));
        Path previewDir = storageService.getPreviewsDir().resolve(id);
        if (Files.exists(previewDir)) {
            try {
                Files.list(previewDir).forEach(path -> deleteIfExists(path));
                Files.deleteIfExists(previewDir);
            } catch (IOException ignored) {
            }
        }
        Path xmlDir = storageService.getXmlDir().resolve(id);
        if (Files.exists(xmlDir)) {
            try {
                Files.list(xmlDir).forEach(path -> deleteIfExists(path));
                Files.deleteIfExists(xmlDir);
            } catch (IOException ignored) {
            }
        }
    }

    public Path getOutputPath(String id) {
        return storageService.getOutputsDir().resolve(id + ".docx");
    }

    public Path getUploadPath(String id) {
        return storageService.getUploadsDir().resolve(id + ".pdf");
    }

    public Path getPreviewPath(String id, int page) {
        return storageService.getPreviewsDir().resolve(id).resolve("page-" + page + ".png");
    }

    private void deleteIfExists(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException ignored) {
        }
    }
}
