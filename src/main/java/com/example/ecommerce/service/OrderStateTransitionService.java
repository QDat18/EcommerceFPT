package com.example.ecommerce.service;

import com.example.ecommerce.entity.*;
import com.example.ecommerce.enums.OrderStatus;
import com.example.ecommerce.exception.BusinessRuleException;
import com.example.ecommerce.repository.OrderStatusHistoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import java.time.Instant;

/** All transition rules live here. Caller holds the order lock and transaction. */
@Service @RequiredArgsConstructor
public class OrderStateTransitionService {
    private final OrderStatusHistoryRepository history;
    private final OrderCancellationStateService cancellation;

    public void requireAllowed(OrderStatus current, OrderStatus next) {
        boolean allowed=switch(current) {
            case PENDING -> next==OrderStatus.AWAITING_PAYMENT || next==OrderStatus.CANCELLED || next==OrderStatus.REJECTED || next==OrderStatus.RETURNED;
            case AWAITING_PAYMENT -> next==OrderStatus.PAID || next==OrderStatus.CANCELLED;
            case PAID -> next==OrderStatus.CONFIRMED;
            case CONFIRMED -> next==OrderStatus.COMPLETED;
            case RETURNED -> next==OrderStatus.PENDING || next==OrderStatus.CANCELLED;
            case COMPLETED, CANCELLED, REJECTED -> false;
        };
        if(!allowed) throw new BusinessRuleException(HttpStatus.CONFLICT,"INVALID_ORDER_TRANSITION","Không được chuyển " + current + " sang " + next);
    }

    @Transactional(propagation=Propagation.MANDATORY)
    public void transition(Order order,OrderStatus next,String reason,String actor) {
        OrderStatus previous=order.getStatus();
        requireAllowed(previous,next);
        if(next==OrderStatus.COMPLETED && order.getPaidAt()==null)
            throw new BusinessRuleException(HttpStatus.CONFLICT,"ORDER_NOT_PAID","Chỉ hoàn thành đơn đã thanh toán.");
        if(next==OrderStatus.CANCELLED || next==OrderStatus.REJECTED) {
            if(order.getPaidAt()!=null)
                throw new BusinessRuleException(HttpStatus.CONFLICT,"ORDER_ALREADY_PAID","Không được hủy đơn đã thanh toán; cần xử lý hoàn tiền riêng.");
            cancellation.close(order,next,reason);
            restoreStock(order);
        }
        order.setStatus(next);
        history.save(OrderStatusHistory.builder().order(order).previousStatus(previous).newStatus(next)
                .reason(reason).changedBy(actor==null?"SYSTEM":actor).createdAt(Instant.now()).build());
    }

    private void restoreStock(Order order) {
        for(OrderItem item:order.getItems()) item.getProduct().setStock(item.getProduct().getStock()+item.getQuantity());
    }
}
