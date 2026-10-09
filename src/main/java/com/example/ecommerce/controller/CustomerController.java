package com.example.ecommerce.controller;

import com.example.ecommerce.dto.request.customer.CreateCustomerRequest;
import com.example.ecommerce.dto.request.customer.UpdateCustomerRequest;
import com.example.ecommerce.dto.request.customer.UpdateMyProfileRequest;
import com.example.ecommerce.dto.response.CustomerResponse;
import com.example.ecommerce.service.CustomerService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.security.Principal;

@RestController
@RequestMapping("/api/customers")
@RequiredArgsConstructor
public class CustomerController {

    private final CustomerService customerService;

    @GetMapping("/me")
    @PreAuthorize("hasAnyRole('ADMIN', 'USER', 'PRODUCT_OWNER')")
    public ResponseEntity<CustomerResponse> getMyProfile(Principal principal) {
        return ResponseEntity.ok(customerService.getMyProfile(principal.getName()));
    }

    @PutMapping("/me")
    @PreAuthorize("hasAnyRole('ADMIN', 'USER', 'PRODUCT_OWNER')")
    public ResponseEntity<CustomerResponse> updateMyProfile(
            @Valid @RequestBody UpdateMyProfileRequest request, Principal principal) {
        UpdateCustomerRequest fields = new UpdateCustomerRequest();
        fields.setName(request.getName().trim());
        fields.setPhone(request.getPhone() == null ? null : request.getPhone().trim());
        return ResponseEntity.ok(customerService.updateMyProfile(fields, principal.getName()));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<CustomerResponse> createCustomer(@Valid @RequestBody CreateCustomerRequest request) {
        CustomerResponse response = customerService.createCustomer(request);
        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<CustomerResponse> updateCustomer(
            @PathVariable Long id,
            @Valid @RequestBody UpdateCustomerRequest request, Principal principal) {
        CustomerResponse response = customerService.updateCustomer(id, request, principal.getName());
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'PRODUCT_OWNER', 'USER')")
    public ResponseEntity<CustomerResponse> getCustomerById(@PathVariable Long id, Principal principal) {
        return ResponseEntity.ok(customerService.getCustomerById(id, principal.getName()));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'PRODUCT_OWNER')")
    public ResponseEntity<Page<CustomerResponse>> getAllCustomers(Pageable pageable) {
        return ResponseEntity.ok(customerService.getAllCustomers(pageable));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deleteCustomer(@PathVariable Long id) {
        customerService.deleteCustomer(id);
        return ResponseEntity.noContent().build();
    }
}
