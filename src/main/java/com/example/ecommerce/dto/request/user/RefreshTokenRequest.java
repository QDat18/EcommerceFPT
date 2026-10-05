package com.example.ecommerce.dto.request.user;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Yêu cầu cấp lại Access Token qua Refresh Token")
public class RefreshTokenRequest {

    @NotBlank(message = "Refresh token khong duoc de trong")
    @Schema(
            description = "Chuỗi Refresh Token hợp lệ (JWT) được trả về khi đăng nhập",
            example = "eyJhbGciOiJIUzUxMiJ9.eyJzdWIiOiJuZ3V5ZW52YW5hIiwidHlwZSI6InJlZnJlc2giLCJleHAiOjE3Mjc2OTgwMDB9.sampleRefreshTokenPayload"
    )
    private String refreshToken;
}
