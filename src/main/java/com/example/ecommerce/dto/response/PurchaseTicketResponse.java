package com.example.ecommerce.dto.response;

import com.example.ecommerce.enums.TicketStatus;
import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PurchaseTicketResponse {
    private Long id;
    private String ticketCode;
    private Long orderId;
    private Long customerId;
    private String customerName;
    private String customerEmail;
    private Long productOwnerId;
    private String productOwnerUsername;
    private TicketStatus status;
    private String poNote;
    private String userNote;
    private OrderResponse order;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
