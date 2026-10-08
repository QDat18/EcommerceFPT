package com.example.ecommerce.dto.request.product;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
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

    @Size(max = 2048, message = "Duong dan anh khong duoc vuot qua 2048 ky tu")
    @Schema(description = "Đường dẫn ảnh sản phẩm, tối đa 2048 ký tự. PUT bỏ qua trường này hoặc gửi null sẽ xóa đường dẫn ảnh.", example = "https://cdn.example.com/products/iphone-16.jpg")
    private String imageUrl;

    @Positive(message = "Gia san pham phai lon hon 0")
    private BigDecimal price;

    @Min(value=0)
    @PositiveOrZero(message = "So luong ton kho phai lon hon hoac bang 0")
    private Integer stock;

    private String status;

    private Long ownerId;
}
