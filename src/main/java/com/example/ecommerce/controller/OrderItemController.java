package com.example.ecommerce.controller;

import com.example.ecommerce.dto.request.order.*;
import com.example.ecommerce.dto.response.OrderResponse;
import com.example.ecommerce.service.OrderItemService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.security.Principal;

@RestController
@RequestMapping("/api/orders/{orderId}/items")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('USER','ADMIN')")
public class OrderItemController {
    private final OrderItemService items;
    @PostMapping
    public OrderResponse add(@PathVariable Long orderId, @Valid @RequestBody OrderItemRequest request, Principal principal) {
        return items.add(orderId, request.getProductId(), request.getQuantity(), principal.getName());
    }
    @PatchMapping("/{productId}")
    public OrderResponse update(@PathVariable Long orderId, @PathVariable Long productId,
            @Valid @RequestBody UpdateOrderItemRequest request, Principal principal) {
        return items.update(orderId, productId, request.getQuantity(), principal.getName());
    }
    @DeleteMapping("/{productId}")
    public OrderResponse delete(@PathVariable Long orderId, @PathVariable Long productId, Principal principal) {
        return items.delete(orderId, productId, principal.getName());
    }
}
