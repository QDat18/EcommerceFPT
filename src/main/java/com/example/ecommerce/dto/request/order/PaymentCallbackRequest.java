package com.example.ecommerce.dto.request.order;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
public record PaymentCallbackRequest(@NotNull Long paymentId,@NotNull Long orderId,@NotNull BigDecimal amount,
        @NotNull @Pattern(regexp="SUCCESS|FAILED") String result,@NotBlank String signature) {}
