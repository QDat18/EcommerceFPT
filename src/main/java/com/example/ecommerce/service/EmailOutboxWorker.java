package com.example.ecommerce.service;

import com.example.ecommerce.service.render.NotificationEmailComposer;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

@Service
@ConditionalOnProperty(name = "app.notification.email-enabled", havingValue = "true")
@RequiredArgsConstructor
@Slf4j
public class EmailOutboxWorker {
    private final EmailOutboxStore store;
    private final JavaMailSender sender;
    private final NotificationEmailComposer composer;
    private final AtomicBoolean running = new AtomicBoolean();

    @Async("notificationExecutor")
    public void drainAsync() {
        if (!running.compareAndSet(false, true)) return;
        try {
            List<EmailOutboxStore.QueuedEmail> batch = store.claimDue();
            for (var email : batch) {
                deliver(email);
            }
        } catch (Exception error) {
            log.error("Email outbox worker failed; scheduled retry will resume it: {}", error.getClass().getSimpleName());
        } finally {
            running.set(false);
        }
    }

    private void deliver(EmailOutboxStore.QueuedEmail email) {
        try {
            MimeMessage mimeMessage = composer.compose(email);
            sender.send(mimeMessage);
            store.markSent(email);
        } catch (Exception error) {
            log.warn("Cannot deliver notification email {}: {}", email.id(), error.getClass().getSimpleName());
            store.markFailed(email, error);
        }
    }
}
