package com.example.ecommerce.dto.request.order;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Yêu cầu quyết định xử lý Ticket từ Product Owner (Phê duyệt / Từ chối / Trả lại)")
public class TicketDecisionRequest {

    @Schema(description = "Lý do hoặc ghi chú phản hồi từ Product Owner (Bắt buộc khi Từ chối hoặc Trả lại)", example = "Đơn hàng hợp lệ, duyệt giao hàng.")
    private String note;
}
