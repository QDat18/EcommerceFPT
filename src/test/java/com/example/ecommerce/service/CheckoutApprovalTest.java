package com.example.ecommerce.service;
import com.example.ecommerce.entity.*;
import com.example.ecommerce.enums.*;
import com.example.ecommerce.exception.BusinessRuleException;
import com.example.ecommerce.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class CheckoutApprovalTest {
    OrderRepository orders=mock(OrderRepository.class);UserRepository users=mock(UserRepository.class);PaymentRepository payments=mock(PaymentRepository.class);OrderStatusHistoryRepository history=mock(OrderStatusHistoryRepository.class);
    OrderStateTransitionService states=new OrderStateTransitionService(history, mock(OrderCancellationStateService.class));
    CheckoutService checkout=new CheckoutService(orders,users,payments,states,mock(JdbcTemplate.class),new ObjectMapper().findAndRegisterModules());
    Order order;String key=UUID.randomUUID().toString();
    @BeforeEach void setup(){var user=User.builder().id(1L).role(Role.USER).build();order=Order.builder().id(1L).customer(Customer.builder().user(user).build()).totalAmount(BigDecimal.TEN).status(OrderStatus.PENDING).build();order.addOrderItem(OrderItem.builder().quantity(1).unitPrice(BigDecimal.TEN).subtotal(BigDecimal.TEN).build());when(orders.findForPayment(1L)).thenReturn(Optional.of(order));when(users.findByUsername("buyer")).thenReturn(Optional.of(user));ReflectionTestUtils.setField(checkout,"timeout",Duration.ofMinutes(15));ReflectionTestUtils.setField(checkout,"baseUrl","http://localhost:8080");when(payments.save(any())).thenAnswer(i->{Payment p=i.getArgument(0);p.setId(7L);return p;});}
    @Test void pendingCannotCheckoutOrAllocatePayment(){var ex=assertThrows(BusinessRuleException.class,()->checkout.checkout(1L,key,"buyer"));assertEquals("ORDER_NOT_APPROVED",ex.getCode());assertEquals(OrderStatus.PENDING,order.getStatus());verifyNoInteractions(payments,history);}
    @Test void approvedOrderCanCheckout(){order.setApprovalStatus("APPROVED");var r=checkout.checkout(1L,key,"buyer");assertEquals(OrderStatus.AWAITING_PAYMENT,order.getStatus());assertEquals(7L,r.paymentId());assertEquals(BigDecimal.TEN,r.amount());}
    @Test void legacyPaidConfirmedOrderCannotCheckoutAgain(){order.setStatus(OrderStatus.CONFIRMED);order.setPaidAt(LocalDateTime.now());var ex=assertThrows(BusinessRuleException.class,()->checkout.checkout(1L,key,"buyer"));assertEquals("ORDER_NOT_CHECKOUTABLE",ex.getCode());verifyNoInteractions(payments);}
    @Test void approvalDoesNotPermitCompletionWithoutPayment(){order.setStatus(OrderStatus.CONFIRMED);var ex=assertThrows(BusinessRuleException.class,()->states.transition(order,OrderStatus.COMPLETED,"COMPLETE","owner"));assertEquals("ORDER_NOT_PAID",ex.getCode());assertEquals(OrderStatus.CONFIRMED,order.getStatus());}
    @Test void paidOrderRequiresConfirmationBeforeCompletion(){order.setStatus(OrderStatus.PAID);order.setPaidAt(LocalDateTime.now());assertThrows(BusinessRuleException.class,()->states.transition(order,OrderStatus.COMPLETED,"COMPLETE","owner"));states.transition(order,OrderStatus.CONFIRMED,"CONFIRM","owner");states.transition(order,OrderStatus.COMPLETED,"COMPLETE","owner");assertEquals(OrderStatus.COMPLETED,order.getStatus());}
}
