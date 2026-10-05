package com.example.ecommerce.dto.request.customer;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
@Schema(description = "Yêu cầu cập nhật thông tin khách hàng")
public class UpdateCustomerRequest {

    @NotBlank(message = "Tên khách hàng không được để trống")
    @Schema(description = "Họ và tên khách hàng", example = "Nguyễn Văn A")
    private String name;

    @Schema(description = "Số điện thoại liên hệ (10-11 chữ số)", example = "0987654321")
    private String phone;

    @Schema(description = "Trạng thái khách hàng (ACTIVE hoặc INACTIVE - chỉ ADMIN được phép cập nhật)", example = "ACTIVE")
    private String status;
}


