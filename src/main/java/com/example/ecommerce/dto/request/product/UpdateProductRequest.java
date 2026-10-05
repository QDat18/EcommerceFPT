package com.example.ecommerce.dto.request.product;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.*;
import java.math.BigDecimal;

@Data
public class UpdateProductRequest {
    @NotBlank(message = "Ten san pham khong duoc de trong")
    private String name;

    private String category;

    @Positive(message = "Gia san pham phai lon hon 0")
    private BigDecimal price;

    @Min(value=0)
    @PositiveOrZero(message = "So luong ton kho phai lon hon hoac bang 0")
    private Integer stock;

    private String status;

    private Long ownerId;
}
