package com.example.ecommerce.service;

import com.example.ecommerce.dto.response.CheckoutResponse;
import com.example.ecommerce.entity.*;
import com.example.ecommerce.enums.*;
import com.example.ecommerce.exception.*;
import com.example.ecommerce.repository.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.util.*;

@Service
@RequiredArgsConstructor
public class CheckoutService {

    private final OrderRepository orders;
    private final UserRepository users;
    private final PaymentRepository payments;
    private final OrderStateTransitionService states;
    private final JdbcTemplate jdbc;
    private final ObjectMapper json;
    @Value("${app.payment.timeout:15m}")
    private Duration timeout;
    @Value("${app.payment.base-url:http://localhost:8080}")
    private String baseUrl;

    @Transactional
    public CheckoutResponse checkout(Long id, String key, String actor) {
        if (key == null || key.isBlank()) {
            throw rule(HttpStatus.BAD_REQUEST, "IDEMPOTENCY_KEY_REQUIRED", "Thiếu Idempotency-Key");
        }
        try {
            if (!UUID.fromString(key).toString().equalsIgnoreCase(key)) {
                throw new IllegalArgumentException();

            }
        } catch (IllegalArgumentException ex) {
            throw rule(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Idempotency-Key phải là UUID");
        }
        key = key.toLowerCase(Locale.ROOT);
        jdbc.queryForObject("SELECT pg_advisory_xact_lock(hashtextextended(?,0))", (rs, row) -> 0, key);
        Order order = orders.findForPayment(id).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn hàng"));
        authorize(order, actor);
        var previous = jdbc.queryForList("SELECT order_id,created_at,response FROM checkout_request WHERE idempotency_key=?", key);
        if (!previous.isEmpty()) {
            var row = previous.getFirst();
            if (((Number) row.get("order_id")).longValue() != id) {
                throw rule(HttpStatus.CONFLICT, "IDEMPOTENCY_KEY_REUSED", "Key đã dùng cho đơn hàng khác");
            }
            Instant created = ((java.sql.Timestamp) row.get("created_at")).toInstant();
            if (created.plus(Duration.ofHours(24)).isAfter(Instant.now())) {
                try {
                    return json.readerFor(CheckoutResponse.class)
                            .without(com.fasterxml.jackson.databind.DeserializationFeature.ADJUST_DATES_TO_CONTEXT_TIME_ZONE)
                            .readValue((String) row.get("response"));
                } catch (java.io.IOException ex) {
                    throw new IllegalStateException("Cannot read checkout receipt", ex);
                }
            }
            jdbc.update("DELETE FROM checkout_request WHERE idempotency_key=?", key);
        }
        if (order.getStatus() == OrderStatus.PENDING && !"APPROVED".equals(order.getApprovalStatus())) {
            throw rule(HttpStatus.CONFLICT, "ORDER_NOT_APPROVED", "Đơn hàng chưa được ADMIN/PO duyệt. Chưa được gửi yêu cầu thanh toán.");
        }
        if (order.getStatus() != OrderStatus.PENDING || order.getPaidAt() != null || order.getItems().isEmpty() || order.getTotalAmount().signum() <= 0) {
            throw rule(HttpStatus.CONFLICT, "ORDER_NOT_CHECKOUTABLE", "Đơn phải ở PENDING, được duyệt, có item và số tiền dương");
        }
        Instant now = Instant.now();
        Payment payment = payments.save(Payment.builder().order(order).amount(order.getTotalAmount()).createdAt(now).expiresAt(now.plus(timeout)).build());
        states.transition(order, OrderStatus.AWAITING_PAYMENT, "CHECKOUT", actor);
        var response = new CheckoutResponse(id, OrderStatus.AWAITING_PAYMENT, payment.getId(), payment.getAmount(),
                baseUrl + "/mock-payment/payments/" + payment.getId(), payment.getExpiresAt().atZone(ZoneId.of("Asia/Ho_Chi_Minh")).toOffsetDateTime());
        try {
            jdbc.update("INSERT INTO checkout_request(idempotency_key,order_id,created_at,response) VALUES(?,?,?,?)", key, id, java.sql.Timestamp.from(now), json.writeValueAsString(response));
        } catch (java.io.IOException ex) {
            throw new IllegalStateException("Cannot store checkout receipt", ex);
        }
        return response;
    }

    public void authorize(Order order, String actor) {
        User user = users.findByUsername(actor).orElseThrow(() -> new AccessDeniedException("Vui lòng đăng nhập"));
        if (user.getRole() != Role.ADMIN && (order.getCustomer().getUser() == null || !order.getCustomer().getUser().getId().equals(user.getId()))) {
            throw new AccessDeniedException("Không có quyền truy cập đơn hàng");
        }
    }

    private BusinessRuleException rule(HttpStatus status, String code, String message) {
        return new BusinessRuleException(status, code, message);
    }
}
