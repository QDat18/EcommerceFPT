package com.example.ecommerce.service;

import com.example.ecommerce.entity.Order;
import com.example.ecommerce.enums.OrderStatus;
import com.example.ecommerce.repository.PaymentRepository;
import com.example.ecommerce.repository.VNPayPaymentAttemptRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Called with the order lock held, inside the same transaction as cancellation.
 */
@Service
@RequiredArgsConstructor
public class OrderCancellationStateService {

    private final PaymentRepository payments;
    private final VNPayPaymentAttemptRepository attempts;
    private final org.springframework.jdbc.core.JdbcTemplate jdbc;

    @Transactional(propagation = Propagation.MANDATORY)
    public void close(Order order, OrderStatus target, String reason) {
        order.setApprovalStatus(target == OrderStatus.REJECTED ? "REJECTED" : "CANCELLED");
        jdbc.update("UPDATE order_category_approval SET status='CANCELLED' WHERE order_id=? AND status<>'REJECTED'", order.getId());
        String paymentStatus = "PAYMENT_TIMEOUT".equals(reason) || "ORDER_EXPIRED".equals(reason)
                ? "EXPIRED" : "PAYMENT_FAILED".equals(reason) ? "FAILED" : "CANCELLED";
        // Preserve SUCCESS/FAILED/EXPIRED/REFUND_REQUIRED receipts and their audit data.
        for (var payment : payments.findByOrderIdAndStatus(order.getId(), "PENDING")) {
            if ("PENDING".equals(payment.getStatus())) {
                payment.setStatus(paymentStatus);
            }
        }
        for (var attempt : attempts.findByOrderIdAndStatus(order.getId(), "PENDING")) {
            if ("PENDING".equals(attempt.getStatus())) {
                attempt.setStatus(paymentStatus);
            }
        }
    }
}
