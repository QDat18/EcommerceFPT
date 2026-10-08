package com.example.ecommerce.dto.response;

import com.example.ecommerce.enums.OrderStatus;
import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderApprovalHistoryResponse {
    public String getChangedBy() { return username; }
    public String getReason() { return note; }
    private Long id;
    private Long orderId;
    private String username;
    private String role;
    private OrderStatus previousStatus;
    private OrderStatus newStatus;
    private String action;
    private String note;
    private LocalDateTime createdAt;
}
