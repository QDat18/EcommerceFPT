package com.example.ecommerce.service;

import com.example.ecommerce.dto.response.OrderResponse;
import com.example.ecommerce.entity.Customer;
import com.example.ecommerce.entity.Order;
import com.example.ecommerce.enums.OrderStatus;
import com.example.ecommerce.mapper.OrderMapper;
import com.example.ecommerce.repository.CustomerRepository;
import com.example.ecommerce.repository.OrderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DemoPaymentServiceTest {
    private OrderRepository orders;
    private CustomerRepository customers;
    private OrderMapper mapper;
    private MockEnvironment environment;
    private DemoPaymentService service;
    private final com.example.ecommerce.repository.PaymentRepository payments=mock(com.example.ecommerce.repository.PaymentRepository.class);

    @BeforeEach
    void setup() {
        orders = mock(OrderRepository.class);
        customers = mock(CustomerRepository.class);
        mapper = mock(OrderMapper.class);
        environment = new MockEnvironment();
        service = new DemoPaymentService(orders, customers, mapper, environment, mock(OrderStateTransitionService.class), payments, mock(org.springframework.context.ApplicationEventPublisher.class));
    }

    @Test
    void flagCannotEnableDemoPaymentsOutsideDemoProfile() {
        ReflectionTestUtils.setField(service, "demoEnabled", true);
        environment.setActiveProfiles("production");
        assertThrows(AccessDeniedException.class, () -> service.pay(1L, "alice", "bank"));
        verifyNoInteractions(orders, customers, mapper);
    }

    @Test
    void demoProfileCannotBypassDisabledFlag() {
        environment.setActiveProfiles("demo");
        ReflectionTestUtils.setField(service, "demoEnabled", false);
        assertThrows(AccessDeniedException.class, () -> service.pay(1L, "alice", "bank"));
        verifyNoInteractions(orders, customers, mapper);
    }

    @Test
    void enabledDemoProfilePreservesExistingPaymentFlow() {
        environment.setActiveProfiles("demo");
        ReflectionTestUtils.setField(service, "demoEnabled", true);
        Customer customer = Customer.builder().id(1L).build();
        Order order = Order.builder().id(1L).customer(customer).status(OrderStatus.AWAITING_PAYMENT).totalAmount(java.math.BigDecimal.TEN).build();
        var payment=com.example.ecommerce.entity.Payment.builder().amount(java.math.BigDecimal.TEN).status("PENDING").expiresAt(java.time.Instant.now().plusSeconds(100)).build();
        when(payments.findFirstByOrderIdOrderByIdDesc(1L)).thenReturn(Optional.of(payment));
        OrderResponse response = OrderResponse.builder().id(1L).build();
        when(customers.findByUserUsername("alice")).thenReturn(Optional.of(customer));
        when(orders.findForPayment(1L)).thenReturn(Optional.of(order));
        when(mapper.toResponse(order)).thenReturn(response);
        assertSame(response, service.pay(1L, "alice", "bank"));
        assertNotNull(order.getPaidAt());
        assertEquals("SUCCESS",payment.getStatus());
        assertEquals(OrderStatus.AWAITING_PAYMENT, order.getStatus());
        assertEquals("DEMO_BANK", order.getPaymentMethod());
        verify(orders).saveAndFlush(order);
    }
}
