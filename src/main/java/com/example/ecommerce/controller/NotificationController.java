package com.example.ecommerce.controller;

import com.example.ecommerce.dto.response.UserNotificationResponse;
import com.example.ecommerce.service.OrderNotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.security.Principal;
import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
@PreAuthorize("hasRole('USER')")
@RequiredArgsConstructor
public class NotificationController {
    private final OrderNotificationService notifications;

    @GetMapping
    public Page<UserNotificationResponse> list(Pageable pageable, Principal principal) {
        return notifications.list(principal.getName(), pageable);
    }

    @GetMapping("/unread-count")
    public Map<String, Long> unreadCount(Principal principal) {
        return Map.of("count", notifications.unreadCount(principal.getName()));
    }

    @PatchMapping("/{id}/read")
    public ResponseEntity<UserNotificationResponse> markRead(@PathVariable Long id, Principal principal) {
        return ResponseEntity.ok(notifications.markRead(id, principal.getName()));
    }
}
