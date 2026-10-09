package com.example.ecommerce.dto.request.product;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import lombok.*;
import java.math.BigDecimal;

@Data
public class UpdateProductRequest {
    @NotBlank(message = "Ten san pham khong duoc de trong")
    @Size(max = 255, message = "Tên sản phẩm tối đa 255 ký tự")
    private String name;

    @Positive(message = "ID danh mục phải là số nguyên dương")
    @Schema(description = "ID từ GET /api/categories; phải tồn tại và ACTIVE. Khi PUT bỏ qua/null giữ danh mục hiện tại.")
    @com.fasterxml.jackson.databind.annotation.JsonDeserialize(using = com.example.ecommerce.dto.request.StrictIntegerDeserializers.LongValue.class)
    private Long categoryId;

    @Null(message = "Dùng categoryId thay cho category dạng chuỗi")
    @Schema(hidden = true)
    private String category;

    @Size(max = 2048, message = "Duong dan anh khong duoc vuot qua 2048 ky tu")
    @Schema(description = "Đường dẫn ảnh sản phẩm, tối đa 2048 ký tự. PUT bỏ qua trường này hoặc gửi null sẽ xóa đường dẫn ảnh.", example = "https://cdn.example.com/products/iphone-16.jpg")
    private String imageUrl;

    @Positive(message = "Gia san pham phai lon hon 0")
    @Digits(integer = 17, fraction = 2, message = "Giá tối đa 17 chữ số nguyên và 2 chữ số thập phân")
    private BigDecimal price;

    @Min(value=0)
    @PositiveOrZero(message = "So luong ton kho phai lon hon hoac bang 0")
    private Integer stock;

    @Pattern(regexp = "ACTIVE|INACTIVE", message = "Trạng thái phải là ACTIVE hoặc INACTIVE")
    private String status;

    @Positive(message = "Owner ID phải là số nguyên dương")
    private Long ownerId;
}
