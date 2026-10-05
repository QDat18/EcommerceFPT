package com.example.ecommerce.dto.request.order;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Yêu cầu nộp lại phiếu giải trình từ khách hàng sau khi bị Product Owner trả lại")
public class ResubmitTicketRequest {

    @Schema(description = "Nội dung giải trình hoặc thông tin bổ sung từ khách hàng", example = "Đã cập nhật địa chỉ giao hàng chi tiết")
    private String userNote;
}
