package com.example.ecommerce.service;

import com.example.ecommerce.dto.response.OrderResponse;
import com.example.ecommerce.entity.*;
import com.example.ecommerce.enums.*;
import com.example.ecommerce.exception.*;
import com.example.ecommerce.mapper.OrderMapper;
import com.example.ecommerce.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.util.Set;

@Service @RequiredArgsConstructor
public class PaymentMethodService {
    private final OrderRepository orders;
    private final PaymentRepository payments;
    private final UserRepository users;
    private final OrderMapper mapper;
    private final OrderStateTransitionService states;
    private final ApplicationEventPublisher events;

    @Transactional
    public OrderResponse select(Long id, String username, String method) {
        if (!Set.of("VNPAY", "DEMO_BANK", "DEMO_WALLET", "CASH").contains(method))
            throw new BusinessRuleException(HttpStatus.BAD_REQUEST,"INVALID_PAYMENT_METHOD","Phương thức thanh toán không hợp lệ.");
        Order order=order(id);
        if (order.getCustomer().getUser()==null || !order.getCustomer().getUser().getUsername().equals(username))
            throw new AccessDeniedException("Không có quyền thanh toán đơn này.");
        pending(order);
        if (order.getPaymentMethod()!=null && !order.getPaymentMethod().equals(method))
            throw new BusinessRuleException(HttpStatus.CONFLICT,"PAYMENT_METHOD_LOCKED","Đơn đã chọn phương thức thanh toán khác. Không thể đổi giao dịch đang xử lý.");
        order.setPaymentMethod(method);
        return mapper.toResponse(orders.saveAndFlush(order));
    }

    @Transactional
    public OrderResponse confirmCash(Long id, String username) {
        User actor=users.findByUsername(username).orElseThrow(()->new AccessDeniedException("Vui lòng đăng nhập."));
        if (actor.getRole()!=Role.ADMIN && actor.getRole()!=Role.PRODUCT_OWNER)
            throw new AccessDeniedException("Chỉ ADMIN/PO được xác nhận đã thu tiền.");
        Order order=order(id);
        if (!"CASH".equals(order.getPaymentMethod()))
            throw new BusinessRuleException(HttpStatus.CONFLICT,"NOT_CASH_PAYMENT","Đơn không chọn thanh toán tiền mặt.");
        // A retry after collection must not create another event or audit entry.
        if (order.getPaidAt()!=null && Set.of(OrderStatus.PAID,OrderStatus.CONFIRMED,OrderStatus.COMPLETED).contains(order.getStatus()))
            return mapper.toResponse(order);
        Payment payment=pending(order);
        payment.setStatus("SUCCESS");
        order.setPaidAt(LocalDateTime.ofInstant(Instant.now(),ZoneOffset.UTC));
        order.setPaymentReference("CASH-"+payment.getId());
        states.transition(order,OrderStatus.PAID,"CASH_RECEIVED",username);
        events.publishEvent(new PaymentService.OrderPaidEvent(id));
        return mapper.toResponse(orders.saveAndFlush(order));
    }

    private Order order(Long id) { return orders.findForPayment(id).orElseThrow(()->new ResourceNotFoundException("Không tìm thấy đơn hàng.")); }
    private Payment pending(Order order) {
        if (order.getStatus()!=OrderStatus.AWAITING_PAYMENT || order.getPaidAt()!=null)
            throw new BusinessRuleException(HttpStatus.CONFLICT,"INVALID_ORDER_TRANSITION","Đơn không còn chờ thanh toán.");
        Payment payment=payments.findFirstByOrderIdOrderByIdDesc(order.getId()).orElseThrow(()->new ResourceNotFoundException("Không tìm thấy giao dịch thanh toán."));
        if (!"PENDING".equals(payment.getStatus()) || !Instant.now().isBefore(payment.getExpiresAt()))
            throw new BusinessRuleException(HttpStatus.CONFLICT,"PAYMENT_EXPIRED","Giao dịch không còn hiệu lực. Hãy tải lại đơn hàng.");
        if (payment.getAmount().compareTo(order.getTotalAmount())!=0)
            throw new BusinessRuleException(HttpStatus.CONFLICT,"AMOUNT_MISMATCH","Số tiền giao dịch không khớp đơn hàng.");
        return payment;
    }
}
