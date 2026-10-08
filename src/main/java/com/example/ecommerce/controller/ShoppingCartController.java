package com.example.ecommerce.controller;

import com.example.ecommerce.service.ShoppingCartService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/cart")
@RequiredArgsConstructor
public class ShoppingCartController {

    private final ShoppingCartService shoppingCartService;

    @PostMapping("/sync")
    public ResponseEntity<Void> syncCart(@RequestBody SyncCartRequest request) {
        shoppingCartService.syncCart(request.getEmail(), request.getCartDataJson());
        return ResponseEntity.ok().build();
    }

    @PostMapping("/clear")
    public ResponseEntity<Void> clearCart(@RequestBody SyncCartRequest request) {
        shoppingCartService.clearCart(request.getEmail());
        return ResponseEntity.ok().build();
    }

    @Data
    public static class SyncCartRequest {
        private String email;
        private String cartDataJson;
    }
}
