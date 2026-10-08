package com.example.ecommerce.service.render;

import com.example.ecommerce.service.EmailOutboxStore;
import com.example.ecommerce.service.InvoiceService;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.notification.email-enabled", havingValue = "true")
@RequiredArgsConstructor
@Slf4j
public class NotificationEmailComposer {
    private final JavaMailSender sender;
    private final InvoiceService invoiceService;

    @Value("${app.notification.from:}")
    private String from;

    @Value("${MAIL_FROM_NAME:Atelier Shop}")
    private String fromName;

    public MimeMessage compose(EmailOutboxStore.QueuedEmail email) throws Exception {
        MimeMessage mimeMessage = sender.createMimeMessage();
        MimeMessageHelper message = new MimeMessageHelper(mimeMessage, true, "UTF-8");
        message.setFrom(from, fromName);
        message.setTo(email.recipient());
        message.setSubject(email.subject());
        message.setText(email.body(), "ORDER_PAID".equals(email.template()));

        if (!"ORDER_PAID".equals(email.template())) attachInvoiceIfEligible(message, email);
        return mimeMessage;
    }

    private void attachInvoiceIfEligible(MimeMessageHelper message, EmailOutboxStore.QueuedEmail email) {
        if (email.eventKey() != null && email.eventKey().startsWith("order-") &&
           (email.subject().contains("xác nhận") || email.subject().contains("hoàn thành"))) {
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
    }
}
