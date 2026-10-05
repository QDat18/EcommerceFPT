package com.example.ecommerce.controller;

import com.example.ecommerce.dto.request.user.LoginRequest;
import com.example.ecommerce.dto.request.user.RefreshTokenRequest;
import com.example.ecommerce.dto.request.user.RegisterRequest;
import com.example.ecommerce.dto.response.AuthResponse;
import com.example.ecommerce.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "Authentication Controller", description = "Các API xác thực, đăng ký, đăng nhập và cấp mới Access Token")
public class AuthController {

    private final AuthService authService;

    @Operation(summary = "Đăng ký tài khoản người dùng mới")
    @PostMapping("/register")
    public ResponseEntity<String> register(@Valid @RequestBody RegisterRequest request) {
        String message = authService.register(request);
        return new ResponseEntity<>(message, HttpStatus.CREATED);
    }

    @Operation(summary = "Đăng nhập hệ thống, nhận Access Token & Refresh Token")
    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        AuthResponse response = authService.login(request);
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "Làm mới Access Token khi hết hạn bằng Refresh Token")
    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refreshToken(@Valid @RequestBody RefreshTokenRequest request) {
        AuthResponse response = authService.refreshToken(request);
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "Đăng xuất tài khoản, hủy Access Token và Refresh Token")
    @PostMapping("/logout")
    public ResponseEntity<String> logout(HttpServletRequest request) {
        String result = authService.logout(request);
        return ResponseEntity.ok(result);
    }
}
