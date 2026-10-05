package com.example.ecommerce.dto.response;

import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuthResponse {
    private String accessToken;
    private String refreshToken;
    private String tokenType;
    private Long userId;
    private String username;
    private String role;
    private Long customerId;
    private String fullName;
    private String email;
    private String phone;
    private String status;
}
