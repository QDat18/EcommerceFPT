package com.example.ecommerce.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
@Slf4j
public class TokenBlacklistService {

    private final StringRedisTemplate redisTemplate;
    private static final String BLACKLIST_PREFIX = "token_blacklist:";

    public void blacklistToken(String token, long remainingMs) {
        if (token == null || remainingMs <= 0) {
            return;
        }
        redisTemplate.opsForValue().set(BLACKLIST_PREFIX + token, "revoked", remainingMs, TimeUnit.MILLISECONDS);
        log.info("Token đã được đưa vào blacklist thành công với TTL: {} ms", remainingMs);
    }

    public boolean isBlacklisted(String token) {
        if (token == null || token.isBlank()) {
            return false;
        }
        return Boolean.TRUE.equals(redisTemplate.hasKey(BLACKLIST_PREFIX + token));
    }
}
