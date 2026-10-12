package com.example.ecommerce.service;
import com.example.ecommerce.entity.*;
import com.example.ecommerce.enums.*;
import com.example.ecommerce.exception.BusinessRuleException;
import com.example.ecommerce.mapper.OrderMapper;
import com.example.ecommerce.repository.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PaymentMethodServiceTest {
    OrderRepository orders=mock(OrderRepository.class);
    PaymentRepository payments=mock(PaymentRepository.class);
    UserRepository users=mock(UserRepository.class);
    OrderMapper mapper=mock(OrderMapper.class);
    OrderStateTransitionService states=new OrderStateTransitionService(mock(OrderStatusHistoryRepository.class), mock(OrderCancellationStateService.class));
    ApplicationEventPublisher events=mock(ApplicationEventPublisher.class);
    PaymentMethodService service=new PaymentMethodService(orders,payments,users,mapper,states,events);
    Order order;Payment payment;
    @BeforeEach void setup(){
        order=Order.builder().id(1L).customer(Customer.builder().user(User.builder().username("buyer").build()).build()).status(OrderStatus.AWAITING_PAYMENT).totalAmount(BigDecimal.TEN).paymentMethod("CASH").build();
        payment=Payment.builder().id(7L).order(order).amount(BigDecimal.TEN).status("PENDING").expiresAt(Instant.now().plusSeconds(120)).build();
        when(orders.findForPayment(1L)).thenReturn(Optional.of(order));
        when(payments.findFirstByOrderIdOrderByIdDesc(1L)).thenReturn(Optional.of(payment));
        when(users.findByUsername("owner")).thenReturn(Optional.of(User.builder().username("owner").role(Role.ADMIN).build()));
    }
    @Test void poCollectionPaysOnceAndRequiresSeparateApproval(){service.confirmCash(1L,"owner");service.confirmCash(1L,"owner");assertEquals(OrderStatus.PAID,order.getStatus());assertEquals("SUCCESS",payment.getStatus());assertNotNull(order.getPaidAt());assertEquals("CASH-7",order.getPaymentReference());verify(events,times(1)).publishEvent(any(PaymentService.OrderPaidEvent.class));}
    @Test void buyerCannotConfirmCollection(){when(users.findByUsername("buyer")).thenReturn(Optional.of(User.builder().role(Role.USER).build()));assertThrows(AccessDeniedException.class,()->service.confirmCash(1L,"buyer"));verifyNoInteractions(events);}
    @Test void expiredCashCannotBeCollected(){payment.setExpiresAt(Instant.now().minusSeconds(1));assertThrows(BusinessRuleException.class,()->service.confirmCash(1L,"owner"));assertNull(order.getPaidAt());}
    @Test void amountMismatchCannotBeCollected(){payment.setAmount(BigDecimal.ONE);assertThrows(BusinessRuleException.class,()->service.confirmCash(1L,"owner"));assertNull(order.getPaidAt());}
    @Test void onlineOrderCannotBeCollectedAsCash(){order.setPaymentMethod("VNPAY");assertThrows(BusinessRuleException.class,()->service.confirmCash(1L,"owner"));}
    @Test void otherBuyerCannotSelect(){assertThrows(AccessDeniedException.class,()->service.select(1L,"other","CASH"));}
    @Test void selectedMethodCannotBeSwitched(){assertThrows(BusinessRuleException.class,()->service.select(1L,"buyer","VNPAY"));}
    @Test void invalidMethodRejected(){assertThrows(BusinessRuleException.class,()->service.select(1L,"buyer","FAKE"));}
}
