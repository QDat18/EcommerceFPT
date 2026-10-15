package com.example.ecommerce.service;

import com.example.ecommerce.dto.request.order.PaymentCallbackRequest;
import com.example.ecommerce.entity.*;
import com.example.ecommerce.enums.OrderStatus;
import com.example.ecommerce.exception.*;
import com.example.ecommerce.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentService {

    private final PaymentRepository payments;
    private final OrderRepository orders;
    private final OrderStateTransitionService states;
    private final PaymentSignatureService signatures;
    private final ApplicationEventPublisher events;

    @Transactional
    public void callback(PaymentCallbackRequest request) {
        signatures.verify(request);
        Long orderId = payments.findOrderId(request.paymentId()).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy payment"));
        Order order = orders.findForPayment(orderId).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn hàng"));
        Payment payment = payments.findById(request.paymentId()).orElseThrow();
        if (order.getPaymentMethod() != null && !"MOCK".equals(order.getPaymentMethod())) {
            throw new BusinessRuleException(HttpStatus.CONFLICT, "PAYMENT_METHOD_MISMATCH", "Giao dịch này không sử dụng cổng thanh toán demo chung.");
        }
        if (!orderId.equals(request.orderId())) {
            throw new BusinessRuleException(HttpStatus.BAD_REQUEST, "PAYMENT_ORDER_MISMATCH", "Payment không thuộc đơn hàng");
        }
        if (request.amount().compareTo(payment.getAmount()) != 0 || request.amount().compareTo(order.getTotalAmount()) != 0) {
            throw new BusinessRuleException(HttpStatus.BAD_REQUEST, "AMOUNT_MISMATCH", "Số tiền không khớp");
        }
        if (order.getStatus() == OrderStatus.CANCELLED) {
            lateCallback(payment, request.result());
            return;
        }
        if (!"PENDING".equals(payment.getStatus())) {
            return;
        }
        if (order.getStatus() != OrderStatus.AWAITING_PAYMENT) {
            throw new BusinessRuleException(HttpStatus.CONFLICT, "INVALID_ORDER_TRANSITION", "Đơn hàng không chờ thanh toán");
        }
        if (!Instant.now().isBefore(payment.getExpiresAt())) {
            payment.setStatus("EXPIRED");
            states.transition(order, OrderStatus.CANCELLED, "PAYMENT_TIMEOUT", "SYSTEM");
            lateCallback(payment, request.result());
            return;
        }
        payment.setStatus(request.result());
        if ("SUCCESS".equals(request.result())) {
            order.setPaidAt(LocalDateTime.ofInstant(Instant.now(), ZoneOffset.UTC));
            order.setPaymentMethod("MOCK");
            order.setPaymentReference(payment.getId().toString());
            states.transition(order, OrderStatus.PAID, "PAYMENT_SUCCESS", "PAYMENT_GATEWAY");
            events.publishEvent(new OrderPaidEvent(order.getId()));
        } else {
            states.transition(order, OrderStatus.CANCELLED, "PAYMENT_FAILED", "PAYMENT_GATEWAY");
        }
        orders.saveAndFlush(order);
    }

    @Transactional
    public void expire(Long paymentId) {
        Long orderId = payments.findOrderId(paymentId).orElse(null);
        if (orderId == null) {
            return;
        }
        Order order = orders.findForPayment(orderId).orElseThrow();
        Payment payment = payments.findById(paymentId).orElseThrow();
        if (order.getStatus() == OrderStatus.AWAITING_PAYMENT && "PENDING".equals(payment.getStatus()) && !Instant.now().isBefore(payment.getExpiresAt())) {
            payment.setStatus("EXPIRED");
            states.transition(order, OrderStatus.CANCELLED, "PAYMENT_TIMEOUT", "SYSTEM");
            orders.saveAndFlush(order);
        }
    }

    private void lateCallback(Payment payment, String result) {
        if ("SUCCESS".equals(result) && !"REFUND_REQUIRED".equals(payment.getStatus())) {
            payment.setStatus("REFUND_REQUIRED");
            log.warn("Payment {} succeeded after order {} was cancelled; refund required", payment.getId(), payment.getOrder().getId());
        }
    }

    public record OrderPaidEvent(Long orderId) {}
}
