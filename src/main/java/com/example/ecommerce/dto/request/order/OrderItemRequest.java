package com.example.ecommerce.dto.request.order;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderItemRequest {
    @NotNull(message = "ID san pham khong duoc de trong")
    private Long productId;

    @NotNull(message = "So luong khong duoc de trong")
    @jakarta.validation.constraints.Max(99)
    @Min(value=1)
    @Positive(message = "So luong phai lon hon 0")
    @com.fasterxml.jackson.databind.annotation.JsonDeserialize(using = com.example.ecommerce.dto.request.StrictIntegerDeserializers.IntegerValue.class)
    private Integer quantity;
}
