package com.example.ecommerce.service;

import com.example.ecommerce.dto.response.OrderResponse;
import com.example.ecommerce.enums.OrderStatus;
import com.example.ecommerce.exception.DataConstraintException;
import com.example.ecommerce.repository.CustomerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/** Read-only payment preview. Does not create a payment or mark an order as paid. */
@Service
@RequiredArgsConstructor
public class CheckoutService {
    private final OrderService orderService;
    private final CustomerRepository customerRepository;

    @Transactional(readOnly = true)
    public OrderResponse preview(Long orderId, String username) {
        if (!StringUtils.hasText(username)) {
            throw new AccessDeniedException("Vui lòng đăng nhập.");
        }
        var customer = customerRepository.findByUserUsername(username)
                .orElseThrow(() -> new AccessDeniedException("Không tìm thấy hồ sơ khách hàng."));
        var order = orderService.getOrderById(orderId, username);
        if (!customer.getId().equals(order.getCustomerId())) {
            throw new AccessDeniedException("Bạn không có quyền thanh toán đơn hàng này.");
        }
        if (order.getStatus() != OrderStatus.CONFIRMED) {
            throw new DataConstraintException("Chỉ có thể mở thanh toán cho đơn hàng đã được duyệt và chưa hoàn tất.");
        }
        return order;
    }
}
