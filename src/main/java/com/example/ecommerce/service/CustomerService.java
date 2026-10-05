package com.example.ecommerce.service;

import com.example.ecommerce.dto.request.customer.CreateCustomerRequest;
import com.example.ecommerce.dto.request.customer.UpdateCustomerRequest;
import com.example.ecommerce.dto.response.CustomerResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface CustomerService {
    CustomerResponse createCustomer(CreateCustomerRequest request);

    CustomerResponse updateCustomer(Long id, UpdateCustomerRequest request);
    CustomerResponse updateCustomer(Long id, UpdateCustomerRequest request, String currentUsername);

    CustomerResponse getCustomerById(Long id);
    CustomerResponse getCustomerById(Long id, String currentUsername);

    CustomerResponse getMyProfile(String username);
    CustomerResponse updateMyProfile(UpdateCustomerRequest request, String username);

    Page<CustomerResponse> getAllCustomers(Pageable pageable);
    void deleteCustomer(Long id);
}
