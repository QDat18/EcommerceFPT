package com.example.ecommerce.dto.request.product;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import lombok.*;
import java.math.BigDecimal;

@Data
public class CreateProductRequest {
    @NotBlank(message = "Ten san pham khong duoc de trong")
    private String name;

    private String category;

    @Size(max = 2048, message = "Duong dan anh khong duoc vuot qua 2048 ky tu")
    @Schema(description = "Đường dẫn ảnh sản phẩm, tùy chọn; tối đa 2048 ký tự. Backend chỉ lưu đường dẫn.", example = "https://cdn.example.com/products/iphone-16.jpg")
    private String imageUrl;

    @Positive(message = "Gia san pham phai lon hon 0")
    @DecimalMin(value="0.01", message="Gia san pham phai lon hon 0")
    private BigDecimal price;

    @NotNull(message="So luong ton kho khong duoc de trong")
    @PositiveOrZero(message = "So luong ton kho phai lon hon hoac bang 0")
    private Integer stock;

    private String status;

    private Long ownerId;
}
