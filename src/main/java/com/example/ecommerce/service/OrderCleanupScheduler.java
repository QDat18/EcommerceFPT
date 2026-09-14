package com.example.ecommerce.service;

import com.example.ecommerce.entity.Order;
import com.example.ecommerce.entity.OrderItem;
import com.example.ecommerce.entity.Product;
import com.example.ecommerce.enums.OrderStatus;
import com.example.ecommerce.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Slf4j
public class OrderCleanupScheduler {

    private final OrderRepository orderRepository;
    private static final int BATCH_SIZE = 100;

    @Scheduled(cron = "0 0 0 * * *")
    @Transactional
    public void cancelExpiredOrder() {
        log.info("Dang chay lich dinh ky: Kiem tra don hang PENDING qua han");
        LocalDateTime cutoffTime = LocalDateTime.now().minusHours(24);
        Pageable pageable = PageRequest.of(0, BATCH_SIZE);
        int totalCancelled = 0;
        while (true) {
            Page<Order> orderPage = orderRepository.findByStatusAndTime(OrderStatus.PENDING, cutoffTime, pageable);
            if (orderPage.isEmpty()) {
                break;
            }
            LocalDateTime now = LocalDateTime.now();
            for (Order order : orderPage.getContent()) {
                if (order.getItems() != null) {
                    for (OrderItem orderItem : order.getItems()) {
                        Product product = orderItem.getProduct();
                        if (product != null) {
                            product.setStock(product.getStock() + orderItem.getQuantity());
                            product.setUpdatedAt(now);
                        }
                    }
                }
                order.setStatus(OrderStatus.CANCELLED);
                order.setUpdatedAt(now);
                totalCancelled++;
            }
            // neu nhu so luong con lai ma nho hon batch_size => day la lo cuoi
            if (orderPage.getNumberOfElements() < BATCH_SIZE) {
                break;
            }
        }
        log.info("Hoan tat huy va hoan ton kho cho {} don hang", totalCancelled);
    }
}
