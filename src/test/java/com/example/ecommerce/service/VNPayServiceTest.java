package com.example.ecommerce.service;

import com.example.ecommerce.config.VNPayConfig;
import com.example.ecommerce.entity.*;
import com.example.ecommerce.enums.OrderStatus;
import com.example.ecommerce.enums.Role;
import com.example.ecommerce.exception.DataConstraintException;
import com.example.ecommerce.mapper.OrderMapper;
import com.example.ecommerce.repository.OrderRepository;
import com.example.ecommerce.repository.VNPayPaymentAttemptRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class VNPayServiceTest {
    private final OrderRepository orders = mock(OrderRepository.class);
    private final VNPayPaymentAttemptRepository attempts = mock(VNPayPaymentAttemptRepository.class);
    private final OrderMapper mapper = mock(OrderMapper.class);
    private final com.example.ecommerce.repository.PaymentRepository payments=mock(com.example.ecommerce.repository.PaymentRepository.class);
    private VNPayConfig config;
    private VNPayService service;
    private Order order;
    private VNPayPaymentAttempt attempt;

    @BeforeEach
    void setup() {
        config = new VNPayConfig();
        config.vnp_TmnCode = "TESTSHOP";
        config.vnp_HashSecret = "test-only-signing-key";
        config.vnp_PayUrl = "https://example.test/pay";
        config.vnp_ReturnUrl = "http://localhost:8080/api/payment/vnpay-return";
        service = new VNPayService(config, orders, mapper, attempts,
                new OrderStateTransitionService(mock(com.example.ecommerce.repository.OrderStatusHistoryRepository.class), mock(OrderCancellationStateService.class)),
                payments,
                mock(org.springframework.context.ApplicationEventPublisher.class));
        User user = User.builder().id(1L).username("alice").role(Role.USER).build();
        order = Order.builder().id(1L).customer(Customer.builder().user(user).build())
                .status(OrderStatus.AWAITING_PAYMENT).totalAmount(new BigDecimal("100.50")).build();
        attempt = VNPayPaymentAttempt.builder().order(order).txnRef("issued-reference").amountMinor(10050)
                .merchantCode("TESTSHOP").createdAt(Instant.now()).expiresAt(Instant.now().plusSeconds(900)).build();
        when(payments.findFirstByOrderIdOrderByIdDesc(1L)).thenReturn(Optional.of(Payment.builder().amount(new BigDecimal("100.50")).status("PENDING").expiresAt(Instant.now().plusSeconds(100)).build()));
    }

    private void issued() {
        when(attempts.findOrderIdByTxnRef("issued-reference")).thenReturn(Optional.of(1L));
        when(orders.findForPayment(1L)).thenReturn(Optional.of(order));
        when(attempts.findByTxnRef("issued-reference")).thenReturn(Optional.of(attempt));
    }

    private Map<String, String> callback() {
        Map<String, String> params = new TreeMap<>();
        params.put("vnp_TxnRef", "issued-reference");
        params.put("vnp_TmnCode", "TESTSHOP");
        params.put("vnp_Amount", "10050");
        params.put("vnp_ResponseCode", "00");
        params.put("vnp_TransactionStatus", "00");
        params.put("vnp_TransactionNo", "123456");
        params.put("vnp_OrderInfo", "Payment with spaces");
        return sign(params);
    }

    private Map<String, String> sign(Map<String, String> params) {
        String payload = new TreeMap<>(params).entrySet().stream()
                .filter(e -> !e.getKey().equals("vnp_SecureHash"))
                .map(e -> e.getKey() + "=" + URLEncoder.encode(e.getValue(), StandardCharsets.US_ASCII))
                .collect(Collectors.joining("&"));
        params.put("vnp_SecureHash", config.hmacSHA512(config.vnp_HashSecret, payload));
        return params;
    }

    private void rejects(Map<String, String> params) {
        assertThrows(DataConstraintException.class, () -> service.handleVNPayReturn(params));
        assertNull(order.getPaidAt());
        assertNull(attempt.getTransactionNo());
        assertEquals("PENDING", attempt.getStatus());
        verify(orders, never()).saveAndFlush(any());
        verify(attempts, never()).save(any());
    }

    @Test void signatureTamperingIsRejectedBeforeDatabaseReads() {
        var params = callback();
        params.put("vnp_Amount", "1");
        rejects(params);
        verifyNoInteractions(orders, attempts);
    }

    @Test void unissuedReferenceIsRejected() { rejects(callback()); }

    @Test void signedIncorrectAmountCannotPay() {
        issued();
        var params = callback(); params.put("vnp_Amount", "1");
        rejects(sign(params));
    }

    @Test void changedOrderAmountCannotPayOldAttempt() {
        issued(); order.setTotalAmount(new BigDecimal("101")); rejects(callback());
    }

    @Test void wrongMerchantCannotPay() {
        issued(); var params = callback(); params.put("vnp_TmnCode", "OTHERSHOP"); rejects(sign(params));
    }

    @Test void cancelledOrderCannotBeMarkedPaid() {
        issued(); order.setStatus(OrderStatus.CANCELLED); rejects(callback());
    }

    @Test void expiredAttemptCannotPay() {
        issued(); attempt.setExpiresAt(Instant.now().minusSeconds(1)); rejects(callback());
    }

    @Test void failedTransactionStatusCannotPayDespiteResponseCodeZero() {
        issued(); var params = callback(); params.put("vnp_TransactionStatus", "02"); rejects(sign(params));
    }

    @Test void reusedGatewayTransactionCannotPayAnotherOrder() {
        issued(); when(attempts.existsByTransactionNo("123456")).thenReturn(true); rejects(callback());
    }

    @Test void validCallbackAndReplayAreIdempotentWithoutMutatingInput() {
        issued(); var params = Map.copyOf(callback());
        service.handleVNPayReturn(params);
        var paidAt = order.getPaidAt();
        assertNotNull(paidAt);
        assertEquals("123456", order.getPaymentReference());
        assertEquals("SUCCESS", attempt.getStatus());
        service.handleVNPayReturn(params);
        assertEquals(paidAt, order.getPaidAt());
        verify(orders, times(1)).saveAndFlush(order);
        verify(attempts, times(1)).save(attempt);
    }

    @Test void paidOrderCannotBeOverwrittenByAnotherAttempt() {
        issued(); service.handleVNPayReturn(callback());
        reset(orders, attempts);
        attempt.setStatus("PENDING"); attempt.setTransactionNo(null);
        issued();
        assertThrows(DataConstraintException.class, () -> service.handleVNPayReturn(callback()));
        verify(orders, never()).saveAndFlush(any());
    }

    @Test void urlPersistsExactAmountAndUniqueAttemptWithConsistentEncoding() {
        when(orders.findForPayment(1L)).thenReturn(Optional.of(order));
        String first = service.createOrderUrl(1L, "alice", "192.0.2.1");
        String second = service.createOrderUrl(1L, "alice", "192.0.2.1");
        assertNotEquals(first, second);
        var query = Arrays.stream(URI.create(first).getRawQuery().split("&"))
                .map(s -> s.split("=", 2)).collect(Collectors.toMap(p -> p[0],
                        p -> URLDecoder.decode(p[1], StandardCharsets.US_ASCII)));
        assertEquals("10050", query.get("vnp_Amount"));
        assertEquals("192.0.2.1", query.get("vnp_IpAddr"));
        var capture = org.mockito.ArgumentCaptor.forClass(VNPayPaymentAttempt.class);
        verify(attempts, times(2)).save(capture.capture());
        assertEquals(query.get("vnp_TxnRef"), capture.getAllValues().getFirst().getTxnRef());
        assertEquals(10050, capture.getAllValues().getFirst().getAmountMinor());
    }
}
