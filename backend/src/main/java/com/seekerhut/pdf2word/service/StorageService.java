package com.seekerhut.pdf2word.service;

import com.seekerhut.pdf2word.config.Pdf2WordProperties;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

@Service
public class StorageService {
    private final Pdf2WordProperties properties;

    public StorageService(Pdf2WordProperties properties) {
        this.properties = properties;
    }

    @PostConstruct
    public void init() {
        try {
            Files.createDirectories(getUploadsDir());
            Files.createDirectories(getOutputsDir());
            Files.createDirectories(getPreviewsDir());
            Files.createDirectories(getJobsDir());
            Files.createDirectories(getLogsDir());
            Files.createDirectories(getXmlDir());
        } catch (IOException ex) {
            throw new IllegalStateException("无法初始化存储目录", ex);
        }
    }

    public Path getUploadsDir() {
        return Path.of(properties.getStorage().getUploads());
    }

    public Path getOutputsDir() {
        return Path.of(properties.getStorage().getOutputs());
    }

    public Path getPreviewsDir() {
        return Path.of(properties.getStorage().getPreviews());
    }

    public Path getJobsDir() {
        return Path.of(properties.getStorage().getJobs());
    }

    public Path getLogsDir() {
        return Path.of(properties.getStorage().getLogs());
    }

    public Path getXmlDir() {
        String xml = properties.getStorage().getXml();
        if (xml == null || xml.isBlank()) {
            String root = properties.getStorage().getRoot();
            if (root == null || root.isBlank()) {
                throw new IllegalStateException("XML存储目录未配置");
            }
            xml = Path.of(root, "xml").toString();
        }
        return Path.of(xml);
    }
}
