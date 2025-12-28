package com.seekerhut.pdf2word.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.seekerhut.pdf2word.model.Job;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Service
public class JobStore {
    private final StorageService storageService;
    private final ObjectMapper objectMapper;
    private final Map<String, Job> jobs = new ConcurrentHashMap<>();

    public JobStore(StorageService storageService, ObjectMapper objectMapper) {
        this.storageService = storageService;
        this.objectMapper = objectMapper;
    }

    @PostConstruct
    public void load() {
        Path jobsDir = storageService.getJobsDir();
        if (!Files.exists(jobsDir)) {
            return;
        }
        try {
            Files.list(jobsDir)
                    .filter(path -> path.getFileName().toString().endsWith(".json"))
                    .forEach(path -> {
                        try {
                            Job job = objectMapper.readValue(path.toFile(), Job.class);
                            jobs.put(job.getId(), job);
                        } catch (IOException ignored) {
                        }
                    });
        } catch (IOException ignored) {
        }
    }

    public Job create(Job job) {
        Instant now = Instant.now();
        job.setCreatedAt(now);
        job.setUpdatedAt(now);
        jobs.put(job.getId(), job);
        persist(job);
        return job;
    }

    public void update(Job job) {
        job.setUpdatedAt(Instant.now());
        jobs.put(job.getId(), job);
        persist(job);
    }

    public Optional<Job> get(String id) {
        return Optional.ofNullable(jobs.get(id));
    }

    public List<Job> list(int page, int size) {
        List<Job> all = new ArrayList<>(jobs.values());
        all.sort(Comparator.comparing(Job::getCreatedAt).reversed());
        return all.stream()
                .skip((long) page * size)
                .limit(size)
                .collect(Collectors.toList());
    }

    public long count() {
        return jobs.size();
    }

    public boolean delete(String id) {
        Job removed = jobs.remove(id);
        if (removed == null) {
            return false;
        }
        Path jobFile = storageService.getJobsDir().resolve(id + ".json");
        try {
            Files.deleteIfExists(jobFile);
        } catch (IOException ignored) {
        }
        return true;
    }

    private void persist(Job job) {
        Path path = storageService.getJobsDir().resolve(job.getId() + ".json");
        try {
            objectMapper.writerWithDefaultPrettyPrinter().writeValue(path.toFile(), job);
        } catch (IOException ignored) {
        }
    }
}
