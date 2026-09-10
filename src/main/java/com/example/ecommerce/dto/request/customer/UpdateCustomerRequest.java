package com.example.ecommerce.dto.request.customer;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
public class UpdateCustomerRequest{
    @NotBlank(message="Ten khong duoc de trong")
    private String name;

    private String phone;

    private String status;
}


