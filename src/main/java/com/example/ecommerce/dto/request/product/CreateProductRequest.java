package com.example.ecommerce.dto.request.product;

import jakarta.validation.constraints.*;
import lombok.*;
import java.math.BigDecimal;

@Data
public class CreateProductRequest {
    @NotBlank(message = "Ten san pham khong duoc de trong")
    private String name;

    private String category;

    @Positive(message = "Gia san pham phai lon hon 0")
    @DecimalMin(value="0.01", message="Gia san pham phai lon hon 0")
    private BigDecimal price;

    @NotNull(message="So luong ton kho khong duoc de trong")
    @PositiveOrZero(message = "So luong ton kho phai lon hon hoac bang 0")
    private Integer stock;

    private String status;

    private Long ownerId;
}
