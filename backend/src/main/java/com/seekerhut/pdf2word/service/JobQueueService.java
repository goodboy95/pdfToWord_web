package com.seekerhut.pdf2word.service;

import com.seekerhut.pdf2word.model.Job;
import com.seekerhut.pdf2word.model.JobStatus;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicBoolean;

@Service
public class JobQueueService {
    private final BlockingQueue<String> queue = new LinkedBlockingQueue<>();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Map<String, AtomicBoolean> cancelFlags = new ConcurrentHashMap<>();
    private final ProcessingService processingService;
    private final JobStore jobStore;
    private final SseService sseService;
    private final JobLogService jobLogService;

    public JobQueueService(ProcessingService processingService,
                           JobStore jobStore,
                           SseService sseService,
                           JobLogService jobLogService) {
        this.processingService = processingService;
        this.jobStore = jobStore;
        this.sseService = sseService;
        this.jobLogService = jobLogService;
    }

    @PostConstruct
    public void start() {
        executor.submit(() -> {
            while (true) {
                String jobId = queue.take();
                Job job = jobStore.get(jobId).orElse(null);
                if (job == null) {
                    continue;
                }
                if (job.getStatus() == JobStatus.CANCELED) {
                    continue;
                }
                job.setStatus(JobStatus.PROCESSING);
                job.setStage("processing");
                jobStore.update(job);
                sseService.emit(job);
                jobLogService.append(job.getId(), "INFO", "开始处理任务。");
                try {
                    processingService.process(jobId, getCancelFlag(jobId));
                } catch (Exception ex) {
                    job.setStatus(JobStatus.FAILED);
                    job.setStage("failed");
                    job.setErrorMessage(ex.getMessage());
                    jobStore.update(job);
                    sseService.emit(job);
                    jobLogService.append(job.getId(), "ERROR", "任务处理失败：" + ex.getMessage());
                }
            }
        });
    }

    public void enqueue(String jobId) {
        queue.offer(jobId);
    }

    public void cancel(String jobId) {
        getCancelFlag(jobId).set(true);
        jobStore.get(jobId).ifPresent(job -> {
            job.setStatus(JobStatus.CANCELED);
            job.setStage("canceled");
            jobStore.update(job);
            sseService.emit(job);
            jobLogService.append(job.getId(), "WARN", "任务被取消。");
        });
    }

    public AtomicBoolean getCancelFlag(String jobId) {
        return cancelFlags.computeIfAbsent(jobId, key -> new AtomicBoolean(false));
    }
}
