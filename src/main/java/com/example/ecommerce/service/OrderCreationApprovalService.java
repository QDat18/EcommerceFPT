package com.example.ecommerce.service;
import com.example.ecommerce.dto.response.OrderResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
@Service @RequiredArgsConstructor
public class OrderCreationApprovalService {
    private final OrderCategoryApprovalService groups;
    public OrderResponse approve(Long id,String username){return groups.approveAll(id,username);}
}
