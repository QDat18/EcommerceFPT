package com.example.ecommerce.service;

import com.example.ecommerce.dto.request.order.CreateOrderRequest;
import com.example.ecommerce.dto.response.OrderResponse;
import com.example.ecommerce.enums.OrderStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface OrderService {
    OrderResponse createOrder(CreateOrderRequest request);

    OrderResponse getOrderById(Long id);

    Page<OrderResponse> getAllOrders(OrderStatus status, Pageable pageable);

    Page<OrderResponse> getOrdersByCustomerId(Long customerId, OrderStatus status, Pageable pageable);

    OrderResponse updateOrderStatus(Long id, OrderStatus newStatus);
}