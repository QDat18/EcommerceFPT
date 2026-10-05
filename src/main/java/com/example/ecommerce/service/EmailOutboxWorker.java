package com.example.ecommerce.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.javamail.MimeMessageHelper;
import jakarta.mail.internet.MimeMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.core.io.ByteArrayResource;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

@Service
@ConditionalOnProperty(name = "app.notification.email-enabled", havingValue = "true")
@RequiredArgsConstructor
@Slf4j
public class EmailOutboxWorker {
    private final EmailOutboxStore store;
    private final JavaMailSender sender;
    private final InvoiceService invoiceService;
    private final AtomicBoolean running = new AtomicBoolean();

    @Value("${app.notification.from:}")
    private String from;

    @Value("${MAIL_FROM_NAME:Atelier Shop}")
    private String fromName;

    @Async("notificationExecutor")
    public void drainAsync() {
        if (!running.compareAndSet(false, true)) return;
        try {
            List<EmailOutboxStore.QueuedEmail> batch;
            do {
                batch = store.claimDue();
                for (var email : batch) {
                    try {
                        MimeMessage mimeMessage = sender.createMimeMessage();
                        MimeMessageHelper message = new MimeMessageHelper(mimeMessage, true, "UTF-8");
                        message.setFrom(from, fromName);
                        message.setTo(email.recipient());
                        message.setSubject(email.subject());
                        message.setText(email.body());
                        
                        // Try to attach invoice if it's a confirmed/completed order, or just placed successfully
                        if (email.eventKey() != null && email.eventKey().startsWith("order-") && 
                           (email.subject().contains("thành công") || email.subject().contains("xác nhận") || email.subject().contains("hoàn thành"))) {
                            try {
                                String[] parts = email.eventKey().split("-");
                                if (parts.length >= 2) {
                                    Long orderId = Long.parseLong(parts[1]);
                                    byte[] pdfBytes = invoiceService.generateInvoicePdf(orderId, null, null);
                                    if (pdfBytes != null) {
                                        message.addAttachment("Invoice_ORD_" + orderId + ".pdf", new ByteArrayResource(pdfBytes));
                                    }
                                }
                            } catch (Exception ignored) {
                                log.warn("Không thể đính kèm hóa đơn cho eventKey: {}", email.eventKey());
                            }
                        }
                        
                        sender.send(mimeMessage);
                        store.markSent(email);
                    } catch (Exception error) {
                        log.warn("Cannot deliver notification email {}: {}", email.id(), error.getClass().getSimpleName());
                        store.markFailed(email, error);
                    }
                }
            } while (!batch.isEmpty());
        } catch (Exception error) {
            log.error("Email outbox worker failed; scheduled retry will resume it: {}", error.getClass().getSimpleName());
        } finally {
            running.set(false);
        }
    }
}
