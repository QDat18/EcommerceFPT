package com.example.ecommerce.service;

import com.example.ecommerce.entity.Order;
import com.example.ecommerce.entity.OrderItem;
import com.example.ecommerce.entity.Product;
import com.example.ecommerce.enums.OrderStatus;
import com.example.ecommerce.repository.OrderRepository;
import com.example.ecommerce.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class OrderCleanupScheduler {

    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final OrderNotificationService orderNotificationService;
    private final OrderStateTransitionService states;

    // Quét đơn hàng quá hạn mỗi 10 phút (đơn PENDING hoặc RETURNED quá 24 giờ chưa xử lý)
    @Scheduled(fixedRate = 600000)
    @Transactional
    public void cleanupExpiredOrders() {
        LocalDateTime cutoff = LocalDateTime.now().minusHours(24);
        Page<Order> expiredOrders = orderRepository.findByStatusesAndTime(
                List.of(OrderStatus.PENDING, OrderStatus.RETURNED),
                cutoff,
                PageRequest.of(0, 100)
        );

        if (expiredOrders.isEmpty()) {
            return;
        }

        log.info("Bắt đầu xử lý hủy {} đơn hàng quá hạn chưa thanh toán/chưa duyệt...", expiredOrders.getNumberOfElements());
        for (Order order : expiredOrders.getContent()) {
            order = orderRepository.findForPayment(order.getId()).orElseThrow();
            if (order.getStatus() != OrderStatus.PENDING && order.getStatus() != OrderStatus.RETURNED) continue;
            if (order.getPaidAt()!=null) continue;
            LocalDateTime latest=order.getUpdatedAt()!=null?order.getUpdatedAt():order.getCreatedAt();
            if(latest!=null&&!latest.isBefore(cutoff))continue;
            states.transition(order, OrderStatus.CANCELLED, "ORDER_EXPIRED", "SYSTEM");
            orderRepository.save(order);
            orderNotificationService.record(order, OrderStatus.CANCELLED, false);
            log.info("Đã tự động hủy đơn hàng ID: {} do quá hạn 24 giờ", order.getId());
        }
    }
}
