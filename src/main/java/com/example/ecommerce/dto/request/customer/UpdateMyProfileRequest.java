package com.example.ecommerce.dto.request.customer;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** Self-service fields only. Identity, email, role and status are never applied. */
@Data
public class UpdateMyProfileRequest {
    @NotBlank(message = "Tên khách hàng không được để trống")
    @Size(max = 255, message = "Họ tên tối đa 255 ký tự")
    @Pattern(regexp = "^[^\\p{Cc}]+$", message = "Họ tên không được chứa ký tự điều khiển")
    private String name;

    @Pattern(regexp = "^(|0[0-9]{9}|\\+84[0-9]{9})$", message = "Dùng 10 số bắt đầu bằng 0 hoặc +84 và 9 số")
    private String phone;
}
