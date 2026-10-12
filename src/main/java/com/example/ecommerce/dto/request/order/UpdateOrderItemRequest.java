package com.example.ecommerce.dto.request.order;

import jakarta.validation.constraints.*;
import lombok.Data;

@Data
public class UpdateOrderItemRequest {
    @NotNull @Min(1) @Max(99)
    @com.fasterxml.jackson.databind.annotation.JsonDeserialize(using = com.example.ecommerce.dto.request.StrictIntegerDeserializers.IntegerValue.class)
    private Integer quantity;
}
