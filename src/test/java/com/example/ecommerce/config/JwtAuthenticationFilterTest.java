package com.example.ecommerce.config;

import com.example.ecommerce.service.TokenBlacklistService;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.test.util.ReflectionTestUtils;

import java.security.SecureRandom;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class JwtAuthenticationFilterTest {
    private JwtTokenProvider tokens;
    private UserDetailsService users;
    private TokenBlacklistService blacklist;
    private JwtAuthenticationFilter filter;
    private FilterChain chain;
    private MockHttpServletRequest request;
    private MockHttpServletResponse response;

    @BeforeEach
    void setup() {
        SecurityContextHolder.clearContext();
        byte[] key = new byte[64];
        new SecureRandom().nextBytes(key);
        tokens = new JwtTokenProvider();
        ReflectionTestUtils.setField(tokens, "jwtSecret", Base64.getEncoder().encodeToString(key));
        ReflectionTestUtils.setField(tokens, "accessTokenExpirationInMs", 900000L);
        ReflectionTestUtils.setField(tokens, "refreshTokenExpirationInMs", 604800000L);
        users = mock(UserDetailsService.class);
        blacklist = mock(TokenBlacklistService.class);
        filter = new JwtAuthenticationFilter(tokens, users, blacklist);
        chain = mock(FilterChain.class);
        request = new MockHttpServletRequest("GET", "/api/customers/1");
        response = new MockHttpServletResponse();
    }

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void validActiveAccessTokenAuthenticates() throws Exception {
        bearer(tokens.generateAccessToken("alice", "ROLE_USER"));
        when(users.loadUserByUsername("alice")).thenReturn(User.withUsername("alice").password("unused").roles("USER").build());
        filter.doFilter(request, response, chain);
        verify(chain).doFilter(request, response);
        assertEquals("alice", SecurityContextHolder.getContext().getAuthentication().getName());
    }

    @Test
    void refreshTokenCannotAuthenticateApiRequest() throws Exception {
        bearer(tokens.generateRefreshToken("alice"));
        assertRejected(401);
        verifyNoInteractions(users, blacklist);
    }

    @Test
    void blacklistedAccessTokenCannotAuthenticate() throws Exception {
        String token = tokens.generateAccessToken("alice", "ROLE_USER");
        bearer(token);
        when(blacklist.isBlacklisted(token)).thenReturn(true);
        assertRejected(401);
        verifyNoInteractions(users);
    }

    @Test
    void disabledAccountCannotAuthenticateExistingAccessToken() throws Exception {
        bearer(tokens.generateAccessToken("alice", "ROLE_USER"));
        when(users.loadUserByUsername("alice")).thenReturn(User.withUsername("alice").password("unused").roles("USER").disabled(true).build());
        assertRejected(401);
    }

    @Test
    void deletedAccountCannotAuthenticate() throws Exception {
        bearer(tokens.generateAccessToken("alice", "ROLE_USER"));
        when(users.loadUserByUsername("alice")).thenThrow(new UsernameNotFoundException("deleted"));
        assertRejected(401);
    }

    @Test
    void revocationStorageFailureDoesNotAuthenticate() throws Exception {
        bearer(tokens.generateAccessToken("alice", "ROLE_USER"));
        when(blacklist.isBlacklisted(anyString())).thenThrow(new RedisConnectionFailureException("unavailable"));
        assertRejected(503);
        verifyNoInteractions(users);
    }

    @Test
    void emptyBearerIsRejected() throws Exception {
        bearer("");
        assertRejected(401);
    }

    @Test
    void requestsWithoutBearerContinueForPublicRoutes() throws Exception {
        filter.doFilter(request, response, chain);
        verify(chain).doFilter(request, response);
        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verifyNoInteractions(users, blacklist);
    }

    private void bearer(String token) {
        request.addHeader("Authorization", "Bearer " + token);
    }

    private void assertRejected(int status) throws Exception {
        filter.doFilter(request, response, chain);
        assertEquals(status, response.getStatus());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verifyNoInteractions(chain);
    }
}
