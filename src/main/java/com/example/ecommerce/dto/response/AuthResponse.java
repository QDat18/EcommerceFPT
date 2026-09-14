package com.example.ecommerce.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class AuthResponse{
    public String accessToken;
    public String tokenType = "Bearer";
    public String username;
    public String role;

    public AuthResponse(String accessToken, String username, String role){
        this.accessToken = accessToken;
        this.username = username;
        this.role = role;
    }
}
