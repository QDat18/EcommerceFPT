package com.example.ecommerce.controller;

import com.example.ecommerce.dto.request.user.LoginRequest;
import com.example.ecommerce.dto.request.user.RefreshTokenRequest;
import com.example.ecommerce.dto.request.user.RegisterRequest;
import com.example.ecommerce.dto.response.AuthResponse;
import com.example.ecommerce.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import com.example.ecommerce.exception.ErrorResponse;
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

    @Operation(summary = "Đăng ký tài khoản người dùng mới", description = """
            Username bắt buộc, 3-50 ký tự, chỉ chữ cái không dấu và chữ số.
            Password tối thiểu 8 ký tự, có chữ hoa A-Z, chữ thường a-z, chữ số và ký tự đặc biệt (@#$%^&+=!_).
            Email bắt buộc, đúng định dạng và tối đa 255 ký tự. Phone bắt buộc: 10 chữ số bắt đầu bằng 0
            hoặc +84 kèm 9 chữ số. FullName tùy chọn, mặc định là username.
            HTTP 400 VALIDATION_ERROR trả message chi tiết và errors theo từng trường;
            JSON sai cú pháp trả INVALID_JSON. HTTP 409 trả EMAIL_ALREADY_EXISTS,
            USERNAME_ALREADY_EXISTS hoặc DUPLICATE_RESOURCE nếu cả hai bị trùng.
            """)
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Đăng ký thành công, trả thông báo text"),
            @ApiResponse(responseCode = "400", description = "JSON hoặc dữ liệu từng trường không hợp lệ",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "Tên đăng nhập hoặc email đã tồn tại",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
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
