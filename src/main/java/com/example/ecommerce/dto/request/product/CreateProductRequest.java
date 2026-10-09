package com.example.ecommerce.dto.request.product;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import lombok.*;
import java.math.BigDecimal;

@Data
public class CreateProductRequest {
    @NotBlank(message = "Ten san pham khong duoc de trong")
    @Size(max = 255, message = "Tên sản phẩm tối đa 255 ký tự")
    private String name;

    @NotNull(message = "Vui lòng chọn danh mục")
    @Positive(message = "ID danh mục phải là số nguyên dương")
    @Schema(description = "Bắt buộc: ID từ GET /api/categories; phải tồn tại và ACTIVE.")
    @com.fasterxml.jackson.databind.annotation.JsonDeserialize(using = com.example.ecommerce.dto.request.StrictIntegerDeserializers.LongValue.class)
    private Long categoryId;

    @Null(message = "Dùng categoryId thay cho category dạng chuỗi")
    @Schema(hidden = true)
    private String category;

    @Size(max = 2048, message = "Duong dan anh khong duoc vuot qua 2048 ky tu")
    @Schema(description = "Đường dẫn ảnh sản phẩm, tùy chọn; tối đa 2048 ký tự. Backend chỉ lưu đường dẫn.", example = "https://cdn.example.com/products/iphone-16.jpg")
    private String imageUrl;

    @NotNull(message = "Giá sản phẩm bắt buộc")
    @Positive(message = "Gia san pham phai lon hon 0")
    @DecimalMin(value="0.01", message="Gia san pham phai lon hon 0")
    @Digits(integer = 17, fraction = 2, message = "Giá tối đa 17 chữ số nguyên và 2 chữ số thập phân")
    private BigDecimal price;

    @NotNull(message="So luong ton kho khong duoc de trong")
    @PositiveOrZero(message = "So luong ton kho phai lon hon hoac bang 0")
    private Integer stock;

    @Pattern(regexp = "ACTIVE|INACTIVE", message = "Trạng thái phải là ACTIVE hoặc INACTIVE")
    private String status;

    @Positive(message = "Owner ID phải là số nguyên dương")
    private Long ownerId;
}
