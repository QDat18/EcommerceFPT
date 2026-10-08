package com.example.ecommerce.service;

import com.example.ecommerce.service.render.NotificationEmailComposer;
import jakarta.mail.Multipart;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.Test;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class EmailCompositionTest {
    private final JavaMailSender sender = mock(JavaMailSender.class);
    private final InvoiceService invoices = mock(InvoiceService.class);

    private NotificationEmailComposer composer() {
        when(sender.createMimeMessage()).thenAnswer(invocation -> new MimeMessage(Session.getInstance(new Properties())));
        NotificationEmailComposer composer = new NotificationEmailComposer(sender, invoices);
        ReflectionTestUtils.setField(composer, "from", "shop@example.com");
        ReflectionTestUtils.setField(composer, "fromName", "Atelier Shop");
        return composer;
    }

    private EmailOutboxStore.QueuedEmail email(String subject) {
        return new EmailOutboxStore.QueuedEmail(1L, "order-7-event", "alice@example.com", subject, "Xin chào Alice", 1, "claim");
    }

    private Multipart parts(MimeMessage message) throws Exception {
        return (Multipart) ((Multipart) message.getContent()).getBodyPart(0).getContent();
    }

    @Test
    void confirmationRetainsPlainTextHeadersAndInvoiceAttachment() throws Exception {
        byte[] pdf = "%PDF-test".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        when(invoices.generateInvoicePdf(7L, null, null)).thenReturn(pdf);
        MimeMessage message = composer().compose(email("Đơn hàng đã được xác nhận #7"));
        message.saveChanges();
        assertEquals("Đơn hàng đã được xác nhận #7", message.getSubject());
        assertEquals("alice@example.com", message.getAllRecipients()[0].toString());
        assertTrue(message.getFrom()[0].toString().contains("shop@example.com"));
        Multipart mixed = (Multipart) message.getContent();
        Multipart related = parts(message);
        assertEquals(2, mixed.getCount());
        assertTrue(related.getBodyPart(0).isMimeType("text/plain"));
        assertEquals("Xin chào Alice", related.getBodyPart(0).getContent());
        assertEquals("Invoice_ORD_7.pdf", mixed.getBodyPart(1).getFileName());
        assertArrayEquals(pdf, mixed.getBodyPart(1).getInputStream().readAllBytes());
    }

    @Test
    void ordinaryNotificationDoesNotRequestInvoice() throws Exception {
        MimeMessage message = composer().compose(email("Đã đặt hàng thành công #7"));
        assertEquals(1, parts(message).getCount());
        verifyNoInteractions(invoices);
    }

    @Test
    void attachmentFailureStillSendsEmailAndMarksSent() {
        when(invoices.generateInvoicePdf(7L, null, null)).thenThrow(new IllegalStateException("PDF unavailable"));
        EmailOutboxStore store = mock(EmailOutboxStore.class);
        var email = email("Đơn hàng đã được xác nhận #7");
        when(store.claimDue()).thenReturn(List.of(email), List.of());
        new EmailOutboxWorker(store, sender, composer()).drainAsync();
        verify(sender).send(any(MimeMessage.class));
        verify(store).markSent(email);
        verify(store, never()).markFailed(any(), any());
    }

    @Test
    void deliveryFailureKeepsRetryOwnershipInWorker() {
        EmailOutboxStore store = mock(EmailOutboxStore.class);
        var email = email("Đã đặt hàng thành công #7");
        when(store.claimDue()).thenReturn(List.of(email), List.of());
        var composer = composer();
        var failure = new org.springframework.mail.MailSendException("unavailable");
        doThrow(failure).when(sender).send(any(MimeMessage.class));
        new EmailOutboxWorker(store, sender, composer).drainAsync();
        verify(store).markFailed(email, failure);
        verify(store, never()).markSent(any());
    }
}
