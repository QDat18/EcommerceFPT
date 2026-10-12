package com.example.ecommerce.controller;
import com.example.ecommerce.dto.response.OrderResponse;
import com.example.ecommerce.service.OrderCreationApprovalService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.security.Principal;
@RestController @RequiredArgsConstructor
public class OrderCreationApprovalController {
    private final OrderCreationApprovalService approvals;
    @PostMapping("/api/orders/{id}/approve") @PreAuthorize("hasRole('ADMIN')")
    public OrderResponse approve(@PathVariable Long id,Principal principal){return approvals.approve(id,principal.getName());}
}
