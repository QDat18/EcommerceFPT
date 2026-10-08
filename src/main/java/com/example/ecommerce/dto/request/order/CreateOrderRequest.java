package com.example.ecommerce.dto.request.order;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateOrderRequest {
    @NotNull(message = "ID khach hang khong duoc de trong")
    private Long customerId;

    @NotEmpty(message = "Don hang phai co it nhat 1 san pham")
    @Valid
    private List<OrderItemRequest> items;

    private String voucherCode;
}