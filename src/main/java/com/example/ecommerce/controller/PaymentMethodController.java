package com.example.ecommerce.controller;
import com.example.ecommerce.dto.response.OrderResponse;
import com.example.ecommerce.service.PaymentMethodService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.security.Principal;

@RestController @RequestMapping("/api/orders") @RequiredArgsConstructor
public class PaymentMethodController {
    private final PaymentMethodService service;
    public record MethodRequest(@NotBlank @Pattern(regexp="VNPAY|DEMO_BANK|DEMO_WALLET|CASH") String method) {}
    @PutMapping("/{id}/payment-method") @PreAuthorize("hasAnyRole('USER','ADMIN')")
    public OrderResponse select(@PathVariable Long id,@Valid @RequestBody MethodRequest body,Principal principal) {
        return service.select(id,principal.getName(),body.method());
    }
    @PostMapping("/{id}/cash/confirm") @PreAuthorize("hasAnyRole('ADMIN','PRODUCT_OWNER')")
    public OrderResponse confirm(@PathVariable Long id,Principal principal) {
        return service.confirmCash(id,principal.getName());
    }
}
