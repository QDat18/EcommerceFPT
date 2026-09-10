package com.example.ecommerce.dto.request.customer;

import jakarta.validation.constraints.Email;
import lombok.*;
import jakarta.validation.constraints.NotBlank;
@Data
public class CreateCustomerRequest {
    @NotBlank(message="Ten khong duoc de trong")
    private String name;

    @NotBlank(message="Email khong duoc de trong")
    @Email(message="Email phai de dung dinh dang")
    private String email;

    private String phone;
}


