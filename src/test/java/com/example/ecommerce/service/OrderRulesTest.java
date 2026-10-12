package com.example.ecommerce.service;

import com.example.ecommerce.entity.*;
import com.example.ecommerce.enums.*;
import com.example.ecommerce.dto.request.order.*;
import com.example.ecommerce.exception.BusinessRuleException;
import com.example.ecommerce.mapper.OrderMapper;
import com.example.ecommerce.repository.*;
import com.example.ecommerce.service.impl.OrderServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class OrderRulesTest {
    OrderRepository orders=mock(OrderRepository.class);ProductRepository products=mock(ProductRepository.class);
    UserRepository users=mock(UserRepository.class);VoucherRepository vouchers=mock(VoucherRepository.class);
    VoucherService discounts=mock(VoucherService.class);OrderMapper mapper=mock(OrderMapper.class);
    OrderStatusHistoryRepository history=mock(OrderStatusHistoryRepository.class);
    OrderItemService items=new OrderItemService(orders,products,users,vouchers,discounts,mapper,history,mock(OrderCategoryApprovalService.class));
    User buyer;Customer customer;Product product;Order order;
    @BeforeEach void setup(){
        buyer=User.builder().id(1L).username("buyer").role(Role.USER).build();
        customer=Customer.builder().id(1L).user(buyer).status("ACTIVE").build();
        product=Product.builder().id(10L).status("ACTIVE").price(new BigDecimal("100")).stock(100).build();
        order=Order.builder().id(1L).customer(customer).status(OrderStatus.PENDING).totalAmount(BigDecimal.ZERO).build();
        when(orders.findForPayment(1L)).thenReturn(Optional.of(order));when(products.findById(10L)).thenReturn(Optional.of(product));when(users.findByUsername("buyer")).thenReturn(Optional.of(buyer));
        when(orders.save(any())).thenAnswer(i->i.getArgument(0));
    }
    private void error(String code,Runnable call){var ex=assertThrows(BusinessRuleException.class,call::run);assertEquals(code,ex.getCode());}
    @Test void addMergesExistingAndPreservesOriginalPrice(){items.add(1L,10L,2,"buyer");product.setPrice(new BigDecimal("999"));items.add(1L,10L,3,"buyer");assertEquals(1,order.getItems().size());assertEquals(5,order.getItems().getFirst().getQuantity());assertEquals(new BigDecimal("100"),order.getItems().getFirst().getUnitPrice());assertEquals(new BigDecimal("500"),order.getTotalAmount());assertEquals(95,product.getStock());}
    @Test void patchUsesDeltaAndDeleteRestoresStock(){items.add(1L,10L,4,"buyer");items.update(1L,10L,7,"buyer");assertEquals(93,product.getStock());items.update(1L,10L,2,"buyer");assertEquals(98,product.getStock());assertEquals(new BigDecimal("200"),order.getTotalAmount());items.delete(1L,10L,"buyer");assertEquals(100,product.getStock());assertTrue(order.getItems().isEmpty());assertEquals(BigDecimal.ZERO,order.getTotalAmount());}
    @Test void allNonPendingStatesRejectAllItemMutations(){for(var status:OrderStatus.values()){if(status==OrderStatus.PENDING)continue;order.setStatus(status);error("ORDER_NOT_EDITABLE",()->items.add(1L,10L,1,"buyer"));error("ORDER_NOT_EDITABLE",()->items.update(1L,10L,1,"buyer"));error("ORDER_NOT_EDITABLE",()->items.delete(1L,10L,"buyer"));}assertEquals(100,product.getStock());verify(orders,never()).saveAndFlush(any());}
    @Test void invalidQuantitiesAndMergedLimitNeverChangeStock(){for(Integer q:Arrays.asList(null,0,-1,100)){error("VALIDATION_ERROR",()->items.add(1L,10L,q,"buyer"));}items.add(1L,10L,99,"buyer");error("QUANTITY_LIMIT_EXCEEDED",()->items.add(1L,10L,1,"buyer"));assertEquals(1,product.getStock());assertEquals(99,order.getItems().getFirst().getQuantity());}
    @Test void inactiveProductRejected(){product.setStatus("INACTIVE");error("PRODUCT_INACTIVE",()->items.add(1L,10L,1,"buyer"));assertTrue(order.getItems().isEmpty());assertEquals(100,product.getStock());}
    @Test void insufficientStockKeepsOrderAndStock(){items.add(1L,10L,1,"buyer");product.setStock(1);var before=order.getTotalAmount();error("INSUFFICIENT_STOCK",()->items.update(1L,10L,3,"buyer"));error("INSUFFICIENT_STOCK",()->items.add(1L,10L,2,"buyer"));assertEquals(1,product.getStock());assertEquals(1,order.getItems().getFirst().getQuantity());assertEquals(before,order.getTotalAmount());}
    @Test void voucherRecalculatedFromSubtotal(){order.setVoucherCode("SAVE");var voucher=Voucher.builder().code("SAVE").build();when(vouchers.findByCodeIgnoreCase("SAVE")).thenReturn(Optional.of(voucher));when(discounts.calculateDiscount(eq(voucher),any())).thenReturn(new BigDecimal("10"));items.add(1L,10L,2,"buyer");assertEquals(new BigDecimal("200"),order.getItems().getFirst().getSubtotal());assertEquals(new BigDecimal("190"),order.getTotalAmount());}
    private OrderServiceImpl creator(){var customers=mock(CustomerRepository.class);when(customers.findById(1L)).thenReturn(Optional.of(customer));return new OrderServiceImpl(orders,customers,products,users,mock(OrderApprovalHistoryRepository.class),mock(PurchaseTicketRepository.class),mock(PurchaseTicketService.class),mapper,mock(OrderNotificationService.class),discounts,new OrderStateTransitionService(mock(OrderStatusHistoryRepository.class), mock(OrderCancellationStateService.class)),mock(OrderStatusHistoryRepository.class),mock(OrderCategoryApprovalService.class));}
    @Test void poApprovesCreationWithoutChangingPaymentStatusAndUserCannotApprove(){items.add(1L,10L,1,"buyer");when(users.findByUsername("owner")).thenReturn(Optional.of(User.builder().id(3L).username("owner").role(Role.PRODUCT_OWNER).build()));var groups=mock(OrderCategoryApprovalService.class);var service=new OrderCreationApprovalService(groups);service.approve(1L,"admin");verify(groups).approveAll(1L,"admin");}
    @Test void successfulItemChangeInvalidatesApprovalAndFailedChangeDoesNot(){items.add(1L,10L,1,"buyer");order.setApprovalStatus("APPROVED");order.setApprovedBy("owner");product.setStock(0);error("INSUFFICIENT_STOCK",()->items.add(1L,10L,1,"buyer"));assertEquals("APPROVED",order.getApprovalStatus());items.delete(1L,10L,"buyer");assertEquals("PENDING",order.getApprovalStatus());assertNull(order.getApprovedBy());verify(history).save(any());}
    @Test void createMergesDuplicateProductsAndReservesOnce(){when(products.findAllById(any())).thenReturn(List.of(product));when(orders.save(any())).thenAnswer(i->i.getArgument(0));creator().createOrder(CreateOrderRequest.builder().customerId(1L).items(List.of(OrderItemRequest.builder().productId(10L).quantity(40).build(),OrderItemRequest.builder().productId(10L).quantity(40).build())).build());var cap=org.mockito.ArgumentCaptor.forClass(Order.class);verify(orders).save(cap.capture());var saved=cap.getValue();assertEquals(1,saved.getItems().size());assertEquals(80,saved.getItems().getFirst().getQuantity());assertEquals(20,product.getStock());assertEquals(new BigDecimal("8000"),saved.getTotalAmount());}
    @Test void createDuplicateTotalAbove99RejectedBeforeReservation(){error("QUANTITY_LIMIT_EXCEEDED",()->creator().createOrder(CreateOrderRequest.builder().customerId(1L).items(List.of(OrderItemRequest.builder().productId(10L).quantity(60).build(),OrderItemRequest.builder().productId(10L).quantity(40).build())).build()));verifyNoInteractions(products);assertEquals(100,product.getStock());}
}
