package com.example.ecommerce.service;

import com.example.ecommerce.dto.request.order.PaymentCallbackRequest;
import com.example.ecommerce.exception.BusinessRuleException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.math.BigDecimal;
import java.util.HexFormat;

@Component
public class PaymentSignatureService {
    private final String secret;
    public PaymentSignatureService(@Value("${app.payment.hmac-secret:}") String secret) { this.secret=secret; }
    @jakarta.annotation.PostConstruct
    public void validateConfiguration() {
        if(secret==null || secret.isBlank()) throw new IllegalStateException("PAYMENT_HMAC_SECRET must be configured");
    }
    public String sign(Long paymentId,Long orderId,BigDecimal amount,String result) {
        if(secret==null || secret.isBlank()) throw new IllegalStateException("PAYMENT_HMAC_SECRET must be configured");
        try {
            Mac mac=Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8),"HmacSHA256"));
            String payload=paymentId+"|"+orderId+"|"+amount.stripTrailingZeros().toPlainString()+"|"+result;
            return HexFormat.of().formatHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
        } catch(java.security.GeneralSecurityException ex) { throw new IllegalStateException("Cannot sign payment",ex); }
    }
    public void verify(PaymentCallbackRequest request) {
        String expected=sign(request.paymentId(),request.orderId(),request.amount(),request.result());
        if(!MessageDigest.isEqual(expected.getBytes(StandardCharsets.US_ASCII),
                request.signature().toLowerCase(java.util.Locale.ROOT).getBytes(StandardCharsets.US_ASCII)))
            throw new BusinessRuleException(HttpStatus.UNAUTHORIZED,"INVALID_SIGNATURE","Chữ ký thanh toán không hợp lệ");
    }
}
