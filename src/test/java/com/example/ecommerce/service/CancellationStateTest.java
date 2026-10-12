package com.example.ecommerce.service;
import com.example.ecommerce.entity.*;
import com.example.ecommerce.enums.OrderStatus;
import com.example.ecommerce.repository.*;
import com.example.ecommerce.dto.request.order.PaymentCallbackRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CancellationStateTest {
    OrderRepository orders=mock(OrderRepository.class);PaymentRepository payments=mock(PaymentRepository.class);
    VNPayPaymentAttemptRepository attempts=mock(VNPayPaymentAttemptRepository.class);OrderStatusHistoryRepository history=mock(OrderStatusHistoryRepository.class);
    OrderCancellationStateService cancellation=new OrderCancellationStateService(payments,attempts,mock(org.springframework.jdbc.core.JdbcTemplate.class));
    OrderStateTransitionService states=new OrderStateTransitionService(history,cancellation);
    PaymentService paymentService=new PaymentService(payments,orders,states,mock(PaymentSignatureService.class),mock(org.springframework.context.ApplicationEventPublisher.class));
    OrderCleanupScheduler cleanup=new OrderCleanupScheduler(orders,mock(ProductRepository.class),mock(OrderNotificationService.class),states);
    Order order;Product product;Payment payment;VNPayPaymentAttempt attempt;
    @BeforeEach void setup(){product=Product.builder().id(10L).stock(8).build();order=Order.builder().id(1L).status(OrderStatus.PENDING).approvalStatus("APPROVED").approvedBy("owner").approvedAt(Instant.now().minusSeconds(100)).createdAt(LocalDateTime.now().minusDays(2)).updatedAt(LocalDateTime.now().minusDays(2)).totalAmount(BigDecimal.TEN).build();order.addOrderItem(OrderItem.builder().product(product).quantity(2).build());payment=Payment.builder().id(7L).order(order).status("PENDING").amount(BigDecimal.TEN).expiresAt(Instant.now().minusSeconds(10)).build();attempt=VNPayPaymentAttempt.builder().order(order).status("PENDING").build();when(orders.findForPayment(1L)).thenReturn(Optional.of(order));when(payments.findOrderId(7L)).thenReturn(Optional.of(1L));when(payments.findById(7L)).thenReturn(Optional.of(payment));when(payments.findByOrderIdAndStatus(1L,"PENDING")).thenReturn(List.of(payment));when(attempts.findByOrderIdAndStatus(1L,"PENDING")).thenReturn(List.of(attempt));when(orders.findByStatusesAndTime(any(),any(),any())).thenReturn(new PageImpl<>(List.of(order)));}
    @Test void paymentTimeoutClosesApprovalAndAttemptsAndRestoresStockOnce(){order.setStatus(OrderStatus.AWAITING_PAYMENT);paymentService.expire(7L);paymentService.expire(7L);assertEquals(OrderStatus.CANCELLED,order.getStatus());assertEquals("CANCELLED",order.getApprovalStatus());assertEquals("EXPIRED",payment.getStatus());assertEquals("EXPIRED",attempt.getStatus());assertEquals(10,product.getStock());assertEquals("owner",order.getApprovedBy());verify(history,times(1)).save(argThat(h->"SYSTEM".equals(h.getChangedBy())&&"PAYMENT_TIMEOUT".equals(h.getReason())));}
    @Test void dailyCleanupClosesOldApprovedOrder(){cleanup.cleanupExpiredOrders();cleanup.cleanupExpiredOrders();assertEquals(OrderStatus.CANCELLED,order.getStatus());assertEquals("CANCELLED",order.getApprovalStatus());assertEquals("EXPIRED",payment.getStatus());assertEquals("EXPIRED",attempt.getStatus());assertEquals(10,product.getStock());verify(history,times(1)).save(any());}
    @Test void refreshedPendingOrderIsNotCancelledFromStaleScan(){order.setUpdatedAt(LocalDateTime.now());cleanup.cleanupExpiredOrders();assertEquals(OrderStatus.PENDING,order.getStatus());assertEquals("APPROVED",order.getApprovalStatus());assertEquals(8,product.getStock());verifyNoInteractions(history);}
    @Test void cleanupCannotCancelPaidOrder(){order.setPaidAt(LocalDateTime.now());payment.setStatus("SUCCESS");cleanup.cleanupExpiredOrders();assertEquals("SUCCESS",payment.getStatus());assertEquals(OrderStatus.PENDING,order.getStatus());verifyNoInteractions(history);}
    @Test void ordinaryCancellationUsesCancelledInsteadOfExpired(){states.transition(order,OrderStatus.CANCELLED,"USER_CANCELLED","buyer");assertEquals("CANCELLED",payment.getStatus());assertEquals("CANCELLED",attempt.getStatus());}
    @Test void paymentFailurePreservesFailedOutcome(){order.setStatus(OrderStatus.AWAITING_PAYMENT);payment.setExpiresAt(Instant.now().plusSeconds(100));paymentService.callback(new PaymentCallbackRequest(7L,1L,BigDecimal.TEN,"FAILED","test-signature"));assertEquals("FAILED",payment.getStatus());assertEquals("FAILED",attempt.getStatus());assertEquals("CANCELLED",order.getApprovalStatus());}
    @Test void recordedSuccessOrRefundIsNeverOverwritten(){payment.setStatus("SUCCESS");attempt.setStatus("SUCCESS");states.transition(order,OrderStatus.CANCELLED,"ORDER_EXPIRED","SYSTEM");assertEquals("SUCCESS",payment.getStatus());assertEquals("SUCCESS",attempt.getStatus());}
    @Test void lateSuccessRequiresRefundAndDoesNotRestoreStockTwice(){order.setStatus(OrderStatus.AWAITING_PAYMENT);paymentService.expire(7L);paymentService.callback(new PaymentCallbackRequest(7L,1L,BigDecimal.TEN,"SUCCESS","test-signature"));assertEquals("REFUND_REQUIRED",payment.getStatus());assertEquals(OrderStatus.CANCELLED,order.getStatus());assertEquals(10,product.getStock());verify(history,times(1)).save(any());}
}
