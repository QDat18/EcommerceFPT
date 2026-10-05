package com.example.ecommerce.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
@Slf4j
public class RefreshTokenService {

    private final StringRedisTemplate redisTemplate;
    private static final String REFRESH_TOKEN_PREFIX = "refresh_token:";
    private static final String USER_REFRESH_TOKEN_PREFIX = "user_refresh_token:";

    public void saveRefreshToken(String username, String refreshToken, long durationMs) {
        // Neu user da co refresh token cu, xoa no di
        String oldToken = redisTemplate.opsForValue().get(USER_REFRESH_TOKEN_PREFIX + username);
        if (oldToken != null) {
            redisTemplate.delete(REFRESH_TOKEN_PREFIX + oldToken);
        }

        redisTemplate.opsForValue().set(REFRESH_TOKEN_PREFIX + refreshToken, username, durationMs, TimeUnit.MILLISECONDS);
        redisTemplate.opsForValue().set(USER_REFRESH_TOKEN_PREFIX + username, refreshToken, durationMs, TimeUnit.MILLISECONDS);
        log.info("Luu Refresh Token moi cho user '{}' vao Redis voi TTL: {} ms", username, durationMs);
    }

    public String getUsernameFromRefreshToken(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            return null;
        }
        return redisTemplate.opsForValue().get(REFRESH_TOKEN_PREFIX + refreshToken);
    }

    public void deleteRefreshToken(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            return;
        }
        String username = redisTemplate.opsForValue().get(REFRESH_TOKEN_PREFIX + refreshToken);
        redisTemplate.delete(REFRESH_TOKEN_PREFIX + refreshToken);
        if (username != null) {
            redisTemplate.delete(USER_REFRESH_TOKEN_PREFIX + username);
        }
    }

    public void deleteByUsername(String username) {
        if (username == null || username.isBlank()) {
            return;
        }
        String oldToken = redisTemplate.opsForValue().get(USER_REFRESH_TOKEN_PREFIX + username);
        if (oldToken != null) {
            redisTemplate.delete(REFRESH_TOKEN_PREFIX + oldToken);
        }
        redisTemplate.delete(USER_REFRESH_TOKEN_PREFIX + username);
    }
}
