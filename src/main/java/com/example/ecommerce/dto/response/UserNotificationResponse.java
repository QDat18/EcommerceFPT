package com.example.ecommerce.dto.response;

import java.time.LocalDateTime;

public record UserNotificationResponse(Long id, Long orderId, String title, String message,
                                       LocalDateTime createdAt, LocalDateTime readAt) {
}
