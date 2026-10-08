package com.example.ecommerce.service;

import com.example.ecommerce.dto.response.UserNotificationResponse;
import com.example.ecommerce.entity.Customer;
import com.example.ecommerce.entity.Order;
import com.example.ecommerce.entity.UserNotification;
import com.example.ecommerce.enums.OrderStatus;
import com.example.ecommerce.exception.ResourceNotFoundException;
import com.example.ecommerce.repository.UserNotificationRepository;
import com.example.ecommerce.service.render.OrderNotificationContent;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class OrderNotificationService {
    private final UserNotificationRepository notifications;
    private final JdbcTemplate jdbc;
    private final ApplicationEventPublisher events;
    private final OrderNotificationContent contentRenderer;

    @Value("${app.notification.email-enabled:false}")
    private boolean emailEnabled;
    @Value("${app.notification.legacy-order-emails:false}")
    private boolean legacyOrderEmails;

    @Transactional(propagation = Propagation.MANDATORY)
    public void record(Order order, OrderStatus status, boolean created) {
        if (!created && status != OrderStatus.CONFIRMED
                && status != OrderStatus.REJECTED && status != OrderStatus.CANCELLED) return;

        Customer customer = order.getCustomer();
        String key = "order-" + order.getId() + "-" + UUID.randomUUID();
        var content = contentRenderer.render(order, status);
        LocalDateTime now = LocalDateTime.now();

        if (customer.getUser() != null) {
            UserNotification notification = new UserNotification();
            notification.setUser(customer.getUser());
            notification.setOrder(order);
            notification.setEventKey(key);
            notification.setTitle(content.title());
            notification.setMessage(content.message());
            notification.setCreatedAt(now);
            notifications.save(notification);
        }

        String email = customer.getEmail();
        if (emailEnabled && legacyOrderEmails && StringUtils.hasText(email) && email.contains("@")
                && !email.toLowerCase().endsWith("@ecommerce.local")) {
            jdbc.update("INSERT INTO email_outbox (event_key, recipient, subject, body, status, attempts, next_attempt_at, created_at) "
                            + "VALUES (?, ?, ?, ?, 'PENDING', 0, ?, ?)",
                    key, email.trim(), content.subject(), content.body(),
                    now, now);
            events.publishEvent(new EmailQueuedEvent());
        }
    }

    @Transactional(readOnly = true)
    public Page<UserNotificationResponse> list(String username, Pageable pageable) {
        return notifications.findByUserUsernameOrderByCreatedAtDescIdDesc(username, pageable)
                .map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public long unreadCount(String username) {
        return notifications.countByUserUsernameAndReadAtIsNull(username);
    }

    @Transactional
    public UserNotificationResponse markRead(Long id, String username) {
        UserNotification notification = notifications.findByIdAndUserUsername(id, username)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thông báo."));
        if (notification.getReadAt() == null) notification.setReadAt(LocalDateTime.now());
        return toResponse(notification);
    }

    private UserNotificationResponse toResponse(UserNotification item) {
        return new UserNotificationResponse(item.getId(), item.getOrder().getId(), item.getTitle(),
                item.getMessage(), item.getCreatedAt(), item.getReadAt());
    }

    public record EmailQueuedEvent() {}
}
