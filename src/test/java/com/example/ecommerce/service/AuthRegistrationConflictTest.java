package com.example.ecommerce.service;

import com.example.ecommerce.config.JwtTokenProvider;
import com.example.ecommerce.dto.request.user.RegisterRequest;
import com.example.ecommerce.exception.DuplicateResourceException;
import com.example.ecommerce.repository.CustomerRepository;
import com.example.ecommerce.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class AuthRegistrationConflictTest {
    private final UserRepository users = mock(UserRepository.class);
    private final CustomerRepository customers = mock(CustomerRepository.class);
    private final AuthService auth = new AuthService(users, customers, mock(PasswordEncoder.class),
            mock(AuthenticationManager.class), mock(JwtTokenProvider.class), mock(TokenBlacklistService.class), mock(RefreshTokenService.class));

    private RegisterRequest request() {
        var request = new RegisterRequest();
        request.setUsername("customer01");
        request.setEmail("test@example.com");
        return request;
    }

    @Test void emailConflictDoesNotCreateAnAccount() {
        when(customers.existsByEmail("test@example.com")).thenReturn(true);
        assertThatThrownBy(() -> auth.register(request())).isInstanceOfSatisfying(DuplicateResourceException.class, ex -> {
            assertThat(ex.getCode()).isEqualTo("EMAIL_ALREADY_EXISTS");
            assertThat(ex.getErrors()).containsEntry("email", "Email đã tồn tại");
        });
        verify(users, never()).save(any());
        verify(customers, never()).save(any());
    }

    @Test void bothConflictsAreReturnedInsteadOfStoppingAtUsername() {
        when(users.existsByUsername("customer01")).thenReturn(true);
        when(customers.existsByEmail("test@example.com")).thenReturn(true);
        assertThatThrownBy(() -> auth.register(request())).isInstanceOfSatisfying(DuplicateResourceException.class, ex -> {
            assertThat(ex.getCode()).isEqualTo("DUPLICATE_RESOURCE");
            assertThat(ex.getErrors()).containsKeys("username", "email");
        });
        verify(users, never()).save(any());
        verify(customers, never()).save(any());
    }
}
