package com.example.ecommerce.controller;
import com.example.ecommerce.dto.request.order.PaymentCallbackRequest;
import com.example.ecommerce.service.PaymentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
@RestController @RequiredArgsConstructor
public class PaymentCallbackController {
    private final PaymentService payments;
    @PostMapping("/api/payments/callback")
    public Map<String,String> callback(@Valid @RequestBody PaymentCallbackRequest request) { payments.callback(request); return Map.of("status","OK"); }
}
