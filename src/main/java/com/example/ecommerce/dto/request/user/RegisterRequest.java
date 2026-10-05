package com.example.ecommerce.dto.request.user;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class RegisterRequest {
    @NotBlank(message = "Username khong duoc de trong")
    @Size(min = 3, max = 50, message = "Username phai co do dai tu 3-50 ky tu")
    @Pattern(
            regexp = "^[a-zA-Z0-9]+$",
            message = "Username khong duoc chua ky tu dac biet (@#$%^&+=!_) hoac khoang trang."
    )
    private String username;

    @NotBlank(message = "Password khong duoc de trong")
    @Size(min = 8, message = "Password phai co it nhat 8 ky tu")
    @Pattern(
            regexp = "^(?=.*[0-9])(?=.*[a-z])(?=.*[A-Z])(?=.*[@#$%^&+=!_]).*$",
            message = "Password phai chua it nhat 1 chu so, 1 chu thuong, 1 chu hoa và 1 ky tu dac biet (@#$%^&+=!_)"
    )
    private String password;

    private String fullName;

    private String email;

    private String phone;
}