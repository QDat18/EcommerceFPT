package com.example.ecommerce.service;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@ConditionalOnProperty(name = "app.notification.email-enabled", havingValue = "true")
@RequiredArgsConstructor
public class EmailOutboxWakeup {
    private final EmailOutboxWorker worker;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onQueued(OrderNotificationService.EmailQueuedEvent event) {
        worker.drainAsync();
    }

    @Scheduled(fixedDelay = 30000)
    public void retryPending() {
        worker.drainAsync();
    }
}
