package com.example.ecommerce.controller;
import com.example.ecommerce.dto.response.CheckoutResponse;
import com.example.ecommerce.service.CheckoutService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.security.Principal;
@RestController @RequiredArgsConstructor
public class CheckoutController {
    private final CheckoutService checkout;
    @PostMapping("/api/orders/{id}/checkout") @PreAuthorize("hasAnyRole('USER','ADMIN')")
    public CheckoutResponse checkout(@PathVariable Long id,@RequestHeader(name="Idempotency-Key",required=false) String key,Principal principal) {
        return checkout.checkout(id,key,principal.getName());
    }
}
