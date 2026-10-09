package com.example.ecommerce.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductResponse implements java.io.Serializable {
    private static final long serialVersionUID = 1L;
    private Long id;
    private String name;
    private Long categoryId;
    private String categoryName;
    private String categorySlug;
    @Schema(description = "Alias đọc tương thích của categoryName; không gửi field này trong create/update.")
    private String category;

    @Schema(description = "Đường dẫn ảnh sản phẩm; null nếu chưa có ảnh.", example = "https://cdn.example.com/products/iphone-16.jpg")
    private String imageUrl;
    private BigDecimal price;
    private Integer stock;
    private String status;
    private Long ownerId;
    private String ownerUsername;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
