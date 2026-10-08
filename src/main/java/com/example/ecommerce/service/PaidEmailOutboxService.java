package com.example.ecommerce.service;
import com.example.ecommerce.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.core.env.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.*;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.text.NumberFormat;
import java.util.*;

@Service @RequiredArgsConstructor
public class PaidEmailOutboxService {
    private final OrderRepository orders;
    private final JdbcTemplate jdbc;
    private final TemplateEngine templates;
    private final ApplicationEventPublisher events;
    private final Environment environment;
    @Value("${app.demo.fail-after-paid:false}") private boolean failAfterPaid;

    @TransactionalEventListener(phase=TransactionPhase.BEFORE_COMMIT)
    public void onPaid(PaymentService.OrderPaidEvent event) {
        var order=orders.findById(event.orderId()).orElseThrow();
        // Existing demo/VNPay APIs also complete the checkout payment in this transaction.
        if (!"MOCK".equals(order.getPaymentMethod())) {
            jdbc.update("UPDATE payment SET status='SUCCESS', version=version+1 WHERE order_id=? AND status='PENDING'", order.getId());
        }
        Context context=new Context(Locale.forLanguageTag("vi-VN"));
        context.setVariable("orderId",order.getId());
        context.setVariable("customerName",order.getCustomer().getName());
        context.setVariable("paidAt",order.getPaidAt().atOffset(ZoneOffset.UTC).atZoneSameInstant(ZoneId.of("Asia/Ho_Chi_Minh"))
                .format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")));
        NumberFormat money=NumberFormat.getIntegerInstance(Locale.forLanguageTag("vi-VN"));
        context.setVariable("total",money.format(order.getTotalAmount())+" ₫");
        context.setVariable("items",order.getItems().stream().map(i->new MailItem(i.getProduct().getName(),i.getQuantity(),
                money.format(i.getUnitPrice())+" ₫",money.format(i.getSubtotal())+" ₫")).toList());
        String body=templates.process("mail/order-paid",context);
        var now=java.sql.Timestamp.from(Instant.now());
        jdbc.update("""
            INSERT INTO email_outbox(event_key,template,reference_id,recipient,subject,body,status,attempts,next_attempt_at,created_at)
            VALUES(?, 'ORDER_PAID', ?, ?, ?, ?, 'PENDING', 0, ?, ?)
            ON CONFLICT(template,reference_id) DO NOTHING
            ""","order-paid-"+order.getId(),order.getId(),order.getCustomer().getEmail().trim(),
                "[Shop] Xác nhận thanh toán đơn hàng #"+order.getId(),body,now,now);
        if(failAfterPaid && environment.acceptsProfiles(Profiles.of("demo"))) throw new IllegalStateException("Demo failure after paid outbox");
        events.publishEvent(new OrderNotificationService.EmailQueuedEvent());
    }
    public record MailItem(String name,int quantity,String unitPrice,String subtotal) {}
}
