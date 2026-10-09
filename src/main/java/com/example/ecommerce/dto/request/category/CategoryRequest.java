package com.example.ecommerce.dto.request.category;

import jakarta.validation.constraints.*;
import lombok.Data;

@Data
public class CategoryRequest {
    @NotBlank(message = "Tên danh mục không được để trống")
    @Size(max = 100, message = "Tên danh mục tối đa 100 ký tự")
    private String name;
    @NotBlank(message = "Slug không được để trống")
    @Size(max = 100, message = "Slug tối đa 100 ký tự")
    @Pattern(regexp = "^[a-z0-9]+(?:-[a-z0-9]+)*$", message = "Slug chỉ gồm chữ thường không dấu, số và dấu gạch nối giữa các từ")
    private String slug;
    @Size(max = 500, message = "Mô tả tối đa 500 ký tự")
    private String description;
    @NotBlank(message = "Trạng thái danh mục bắt buộc")
    @Pattern(regexp = "ACTIVE|INACTIVE", message = "Trạng thái phải là ACTIVE hoặc INACTIVE")
    private String status = "ACTIVE";
    @NotNull(message = "Thứ tự hiển thị bắt buộc")
    @PositiveOrZero(message = "Thứ tự hiển thị không được âm")
    @com.fasterxml.jackson.databind.annotation.JsonDeserialize(using = com.example.ecommerce.dto.request.StrictIntegerDeserializers.IntegerValue.class)
    private Integer displayOrder = 0;
}
