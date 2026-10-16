package com.example.ecommerce.dto.response;

import com.example.ecommerce.enums.OrderStatus;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
public class OrderResponse {
    @JsonIgnore
    public Long getOrderId() { return id; }
    private Long id;
    private Long customerId;
    private BigDecimal totalAmount;
    private OrderStatus status;
    private LocalDateTime paidAt;
    private String approvalStatus;
    private String approvedBy;
    private java.time.Instant approvedAt;
    private String paymentReference;
    private String paymentMethod;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private String voucherCode;
    private BigDecimal discountAmount;
    private List<OrderItemResponse> items;
}
