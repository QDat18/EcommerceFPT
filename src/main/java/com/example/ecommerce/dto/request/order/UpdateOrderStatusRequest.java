package com.example.ecommerce.dto.request.order;

import com.example.ecommerce.enums.OrderStatus;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateOrderStatusRequest {
    private OrderStatus status;
    private String note;
}
