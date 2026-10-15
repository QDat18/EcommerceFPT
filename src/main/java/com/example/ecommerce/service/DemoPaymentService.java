package com.example.ecommerce.service;

import com.example.ecommerce.dto.response.OrderResponse;
import com.example.ecommerce.enums.OrderStatus;
import com.example.ecommerce.exception.DataConstraintException;
import com.example.ecommerce.exception.ResourceNotFoundException;
import com.example.ecommerce.mapper.OrderMapper;
import com.example.ecommerce.repository.CustomerRepository;
import com.example.ecommerce.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class DemoPaymentService {

    private final OrderRepository orders;
    private final CustomerRepository customers;
    private final OrderMapper mapper;
    private final Environment environment;
    private final OrderStateTransitionService states;
    private final com.example.ecommerce.repository.PaymentRepository payments;
    private final org.springframework.context.ApplicationEventPublisher events;

    @Value("${app.payment.demo-enabled:false}")
    private boolean demoEnabled;

    @Transactional
    public OrderResponse pay(Long id, String username, String method) {
        if (!demoEnabled || !environment.acceptsProfiles(Profiles.of("demo"))) {
            throw new AccessDeniedException("Thanh toán demo chỉ được bật trong môi trường demo.");
        }
        if (!StringUtils.hasText(username)) {
            throw new AccessDeniedException("Vui lòng đăng nhập.");
        }
        if (!"bank".equals(method) && !"wallet".equals(method)) {
            throw new DataConstraintException("Phương thức thanh toán demo không hợp lệ.");
        }
        var customer = customers.findByUserUsername(username)
                .orElseThrow(() -> new AccessDeniedException("Không tìm thấy khách hàng."));
        var order = orders.findForPayment(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn hàng."));
        if (!customer.getId().equals(order.getCustomer().getId())) {
            throw new AccessDeniedException("Không có quyền thanh toán đơn hàng này.");
        }
        // Repeated requests return the existing receipt, never create another payment.
        if (order.getPaidAt() != null) {
            return mapper.toResponse(order);
        }
        if (order.getStatus() != OrderStatus.AWAITING_PAYMENT) {
            throw new DataConstraintException("Chỉ thanh toán được sau khi checkout.");
        }
        String selected = "bank".equals(method) ? "DEMO_BANK" : "DEMO_WALLET";
        if (order.getPaymentMethod() != null && !selected.equals(order.getPaymentMethod())) {
            throw new DataConstraintException("Phương thức thanh toán không khớp lựa chọn của đơn.");
        }
        var payment = payments.findFirstByOrderIdOrderByIdDesc(id).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy giao dịch thanh toán."));
        if (!"PENDING".equals(payment.getStatus()) || !java.time.Instant.now().isBefore(payment.getExpiresAt())) {
            throw new DataConstraintException("Giao dịch đã hết hạn hoặc không còn chờ thanh toán.");
        }
        if (payment.getAmount().compareTo(order.getTotalAmount()) != 0) {
            throw new DataConstraintException("Số tiền giao dịch không khớp đơn.");
        }
        payment.setStatus("SUCCESS");
        order.setPaidAt(LocalDateTime.ofInstant(java.time.Instant.now(), java.time.ZoneOffset.UTC));
        states.transition(order, OrderStatus.PAID, "PAYMENT_SUCCESS", "PAYMENT_GATEWAY");
        events.publishEvent(new PaymentService.OrderPaidEvent(order.getId()));
        order.setPaymentReference("DEMO-" + UUID.randomUUID());
        order.setPaymentMethod("bank".equals(method) ? "DEMO_BANK" : "DEMO_WALLET");
        orders.saveAndFlush(order);
        return mapper.toResponse(order);
    }
}
