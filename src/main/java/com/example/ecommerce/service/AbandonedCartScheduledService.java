package com.example.ecommerce.service;

import com.example.ecommerce.entity.ShoppingCart;
import com.example.ecommerce.repository.ShoppingCartRepository;
import com.example.ecommerce.service.render.AbandonedCartEmailTemplate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class AbandonedCartScheduledService {

    private final ShoppingCartRepository shoppingCartRepository;
    private final EmailOutboxStore emailOutboxStore;
    private final AbandonedCartEmailTemplate emailTemplate;

    // Run every 15 minutes to check for abandoned carts (modified over 1 hour ago and not yet reminded)
    @Scheduled(cron = "0 */15 * * * *")
    @Transactional
    public void scanAndRecoverAbandonedCarts() {
        // Carts untouched for more than 1 hour (for realistic demo/testing)
        LocalDateTime threshold = LocalDateTime.now().minusHours(1);
        List<ShoppingCart> abandonedCarts = shoppingCartRepository.findByIsRemindedFalseAndUpdatedAtBefore(threshold);

        if (abandonedCarts.isEmpty()) {
            return;
        }

        log.info("Found {} abandoned carts to process for email recovery.", abandonedCarts.size());

        for (ShoppingCart cart : abandonedCarts) {
            try {
                if (cart.getCartDataJson() == null || cart.getCartDataJson().isBlank() || "[]".equals(cart.getCartDataJson().trim())) {
                    cart.setIsReminded(true);
                    shoppingCartRepository.save(cart);
                    continue;
                }

                String recipient = cart.getCustomerEmail();
                String subject = "🛒 Đừng bỏ lỡ! Món hàng yêu thích của bạn vẫn nằm trong giỏ hàng";
                String body = emailTemplate.render(recipient);
                String eventKey = "abandoned-cart-" + cart.getId() + "-" + System.currentTimeMillis();

                emailOutboxStore.queueEmail(recipient, subject, body, eventKey);
                cart.setIsReminded(true);
                shoppingCartRepository.save(cart);

                log.info("Successfully queued abandoned cart recovery email to {}", recipient);
            } catch (Exception ex) {
                log.error("Failed to process abandoned cart ID: {}", cart.getId(), ex);
            }
        }
    }

}
