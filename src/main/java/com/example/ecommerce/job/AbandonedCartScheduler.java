package com.example.ecommerce.job;

import com.example.ecommerce.entity.ShoppingCart;
import com.example.ecommerce.repository.ShoppingCartRepository;
import com.example.ecommerce.service.EmailOutboxStore;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class AbandonedCartScheduler {

    private final ShoppingCartRepository shoppingCartRepository;
    private final EmailOutboxStore emailOutboxStore;

    // Run every hour to check for abandoned carts (older than 24h)
    @Scheduled(fixedRate = 3600000)
    @Transactional
    public void processAbandonedCarts() {
        LocalDateTime threshold = LocalDateTime.now().minusHours(24);
        List<ShoppingCart> abandonedCarts = shoppingCartRepository.findByIsRemindedFalseAndUpdatedAtBefore(threshold);

        int count = 0;
        for (ShoppingCart cart : abandonedCarts) {
            // Ignore empty carts
            if (cart.getCartDataJson() == null || cart.getCartDataJson().equals("[]") || cart.getCartDataJson().isBlank()) {
                continue;
            }

            // Create reminder email
            String subject = "Bạn đã bỏ quên sản phẩm trong giỏ hàng!";
            String body = "Xin chào,<br/><br/>" +
                    "Chúng tôi nhận thấy bạn đã thêm một số sản phẩm tuyệt vời vào giỏ hàng nhưng chưa hoàn tất việc thanh toán. " +
                    "Đừng bỏ lỡ những sản phẩm này nhé! Hãy quay lại cửa hàng để hoàn tất đơn đặt hàng của bạn.<br/><br/>" +
                    "Trân trọng,<br/>Đội ngũ Ecommerce";

            emailOutboxStore.queueEmail(
                    cart.getCustomerEmail(),
                    subject,
                    body,
                    "abandoned-cart-" + java.util.UUID.randomUUID()
            );

            cart.setIsReminded(true);
            shoppingCartRepository.save(cart);
            count++;
        }

        if (count > 0) {
            log.info("Processed {} abandoned carts and scheduled reminder emails.", count);
        }
    }
}
