package com.example.ecommerce.config;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;

class JwtTokenProviderTest {
    private JwtTokenProvider tokens;
    private String secret;

    @BeforeEach
    void setup() {
        byte[] key = new byte[64];
        new SecureRandom().nextBytes(key);
        secret = Base64.getEncoder().encodeToString(key);
        tokens = new JwtTokenProvider();
        ReflectionTestUtils.setField(tokens, "jwtSecret", secret);
        ReflectionTestUtils.setField(tokens, "accessTokenExpirationInMs", 900000L);
        ReflectionTestUtils.setField(tokens, "refreshTokenExpirationInMs", 604800000L);
        tokens.validateConfiguration();
    }

    @Test
    void tokenTypesCannotBeUsedInterchangeably() {
        String access = tokens.generateAccessToken("alice", "ROLE_USER");
        String refresh = tokens.generateRefreshToken("alice");
        assertTrue(tokens.validateAccessToken(access));
        assertFalse(tokens.validateRefreshToken(access));
        assertTrue(tokens.validateRefreshToken(refresh));
        assertFalse(tokens.validateAccessToken(refresh));
        assertEquals("alice", tokens.getUsernameFromJWT(access));
        assertNotEquals(refresh, tokens.generateRefreshToken("alice"));
    }

    @Test
    void legacyUntypedTokensAreRejected() {
        String legacy = Jwts.builder().subject("alice")
                .expiration(new Date(System.currentTimeMillis() + 60000))
                .signWith(Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret))).compact();
        assertFalse(tokens.validateAccessToken(legacy));
        assertFalse(tokens.validateRefreshToken(legacy));
    }

    @Test
    void expiredAndMalformedTokensAreRejected() {
        ReflectionTestUtils.setField(tokens, "accessTokenExpirationInMs", -1000L);
        assertFalse(tokens.validateAccessToken(tokens.generateAccessToken("alice", "ROLE_USER")));
        assertFalse(tokens.validateAccessToken("invalid"));
        assertFalse(tokens.validateAccessToken(null));
    }

    @Test
    void jwtSecretIsRequiredAtStartup() {
        ReflectionTestUtils.setField(tokens, "jwtSecret", "");
        assertThrows(IllegalStateException.class, tokens::validateConfiguration);
    }
}
