package com.seekerhut.pdf2word.controller;

import com.seekerhut.pdf2word.dto.ApiResponse;
import com.seekerhut.pdf2word.dto.PagedResult;
import com.seekerhut.pdf2word.dto.PreviewPage;
import com.seekerhut.pdf2word.exception.ApiException;
import com.seekerhut.pdf2word.model.Job;
import com.seekerhut.pdf2word.model.JobStatus;
import com.seekerhut.pdf2word.service.JobLogService;
import com.seekerhut.pdf2word.service.JobService;
import com.seekerhut.pdf2word.service.SseService;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/jobs")
public class JobController {
    private final JobService jobService;
    private final SseService sseService;
    private final JobLogService jobLogService;

    public JobController(JobService jobService, SseService sseService, JobLogService jobLogService) {
        this.jobService = jobService;
        this.sseService = sseService;
        this.jobLogService = jobLogService;
    }

    @PostMapping
    public ApiResponse<Job> upload(@RequestPart("file") MultipartFile file,
                                   @RequestParam(value = "pageRange", required = false) String pageRange) {
        return ApiResponse.ok(jobService.createJob(file, pageRange));
    }

    @GetMapping
    public ApiResponse<PagedResult<Job>> list(@RequestParam(value = "page", defaultValue = "0") int page,
                                              @RequestParam(value = "size", defaultValue = "20") int size) {
        List<Job> jobs = jobService.list(page, size);
        return ApiResponse.ok(new PagedResult<>(jobs, page, size, jobService.count()));
    }

    @GetMapping("/{id}")
    public ApiResponse<Job> detail(@PathVariable("id") String id) {
        return ApiResponse.ok(jobService.get(id));
    }

    @GetMapping("/{id}/download")
    public ResponseEntity<FileSystemResource> download(@PathVariable("id") String id) {
        Job job = jobService.get(id);
        if (job.getStatus() != JobStatus.COMPLETED) {
            throw new ApiException("E_JOB_NOT_READY", "任务未完成");
        }
        Path output = jobService.getOutputPath(id);
        if (!Files.exists(output)) {
            throw new ApiException("E_JOB_OUTPUT_MISSING", "结果文件不存在");
        }
        FileSystemResource resource = new FileSystemResource(output);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + id + ".docx\"")
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(resource);
    }

    @GetMapping("/{id}/preview")
    public ApiResponse<List<PreviewPage>> previewList(@PathVariable("id") String id) {
        Job job = jobService.get(id);
        List<PreviewPage> pages = job.getPreviewPages().stream()
                .map(page -> new PreviewPage(page, "/api/v1/jobs/" + id + "/preview/" + page))
                .collect(Collectors.toList());
        return ApiResponse.ok(pages);
    }

    @GetMapping("/{id}/preview/{page}")
    public ResponseEntity<FileSystemResource> preview(@PathVariable("id") String id,
                                                      @PathVariable("page") int page) {
        Path preview = jobService.getPreviewPath(id, page);
        if (!Files.exists(preview)) {
            throw new ApiException("E_PREVIEW_NOT_FOUND", "预览不存在");
        }
        FileSystemResource resource = new FileSystemResource(preview);
        return ResponseEntity.ok().contentType(MediaType.IMAGE_PNG).body(resource);
    }

    @GetMapping("/{id}/events")
    public SseEmitter events(@PathVariable("id") String id) {
        return sseService.createEmitter(id);
    }

    @GetMapping("/{id}/logs")
    public ApiResponse<List<String>> logs(@PathVariable("id") String id,
                                          @RequestParam(value = "limit", required = false) Integer limit) {
        jobService.get(id);
        return ApiResponse.ok(jobLogService.read(id, limit));
    }

    @PostMapping("/{id}/cancel")
    public ApiResponse<Void> cancel(@PathVariable("id") String id) {
        jobService.cancel(id);
        return ApiResponse.ok(null);
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable("id") String id) {
        jobService.delete(id);
        return ApiResponse.ok(null);
    }
}
