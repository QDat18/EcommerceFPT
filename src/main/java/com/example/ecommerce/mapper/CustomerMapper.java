package com.example.ecommerce.mapper;

import com.example.ecommerce.dto.request.customer.CreateCustomerRequest;
import com.example.ecommerce.dto.request.customer.UpdateCustomerRequest;
import com.example.ecommerce.dto.response.CustomerResponse;
import com.example.ecommerce.entity.Customer;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel="spring", unmappedTargetPolicy= ReportingPolicy.IGNORE)
public interface CustomerMapper {
    Customer toEntity(CreateCustomerRequest request); // anh xa tu Request sang Entity (luu vao DB)
    void updateEntity(@MappingTarget Customer customer, UpdateCustomerRequest request); // Cap nhat data tu Request len Entity (Dung khi update)

    @Mapping(source = "user.id", target = "userId")
    CustomerResponse toResponse(Customer customer); // Tra ve cho Client
}
