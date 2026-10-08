package com.example.ecommerce.service;

import com.example.ecommerce.dto.request.order.CreateOrderRequest;
import com.example.ecommerce.dto.request.order.UpdateOrderStatusRequest;
import com.example.ecommerce.dto.response.OrderApprovalHistoryResponse;
import com.example.ecommerce.dto.response.OrderResponse;
import com.example.ecommerce.enums.OrderStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface OrderService {
    OrderResponse createOrder(CreateOrderRequest request);

    OrderResponse createOrder(CreateOrderRequest request, String currentUsername);

    OrderResponse getOrderById(Long id);

    OrderResponse getOrderById(Long id, String currentUsername);

    Page<OrderResponse> getAllOrders(OrderStatus status, Pageable pageable);

    Page<OrderResponse> getOrdersByCustomerId(Long customerId, OrderStatus status, Pageable pageable);

    Page<OrderResponse> getMyOrders(OrderStatus status, Pageable pageable, String currentUsername);

    OrderResponse updateOrderStatus(Long id, OrderStatus newStatus);

    OrderResponse updateOrderStatus(Long id, UpdateOrderStatusRequest request, String currentUsername);

    List<OrderApprovalHistoryResponse> getOrderApprovalHistory(Long orderId, String currentUsername);

    OrderResponse cancelOrderByUser(Long orderId, String currentUsername);
}
