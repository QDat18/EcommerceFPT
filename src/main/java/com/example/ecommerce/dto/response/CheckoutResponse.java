package com.example.ecommerce.dto.response;
import com.example.ecommerce.enums.OrderStatus;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
public record CheckoutResponse(Long orderId,OrderStatus status,Long paymentId,BigDecimal amount,String paymentUrl,OffsetDateTime expiresAt) {}
