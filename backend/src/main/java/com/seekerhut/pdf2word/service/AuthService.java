package com.seekerhut.pdf2word.service;

import com.seekerhut.pdf2word.config.Pdf2WordProperties;
import com.seekerhut.pdf2word.exception.ApiException;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class AuthService {
    private static final Duration TOKEN_TTL = Duration.ofHours(12);
    private final Pdf2WordProperties properties;
    private final Map<String, Instant> tokens = new ConcurrentHashMap<>();

    public AuthService(Pdf2WordProperties properties) {
        this.properties = properties;
    }

    public String login(String password) {
        String configured = properties.getAuth().getPassword();
        if (configured == null || configured.isBlank()) {
            throw new ApiException("E_AUTH_CONFIG", "未配置登录密码");
        }
        if (!configured.equals(password)) {
            throw new ApiException("E_AUTH_INVALID", "密码错误");
        }
        String token = UUID.randomUUID().toString();
        tokens.put(token, Instant.now().plus(TOKEN_TTL));
        return token;
    }

    public boolean isValid(String token) {
        if (token == null || token.isBlank()) {
            return false;
        }
        Instant expiresAt = tokens.get(token);
        if (expiresAt == null) {
            return false;
        }
        if (Instant.now().isAfter(expiresAt)) {
            tokens.remove(token);
            return false;
        }
        return true;
    }

    public Instant getExpiry(String token) {
        return tokens.get(token);
    }
}
