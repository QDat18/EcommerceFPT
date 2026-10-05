package com.example.ecommerce.mapper;

import com.example.ecommerce.dto.response.OrderItemResponse;
import com.example.ecommerce.dto.response.OrderResponse;
import com.example.ecommerce.entity.Order;
import com.example.ecommerce.entity.OrderItem;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel="spring", unmappedTargetPolicy= ReportingPolicy.IGNORE)
public interface OrderMapper {
    @Mapping(source="customer.id", target="customerId")
    OrderResponse toResponse(Order order);

    @Mapping(source="product.id", target="productId")
    @Mapping(source="product.name", target="productName")
    OrderItemResponse toItemResponse(OrderItem orderItem);
}
