package com.example.ecommerce.service.impl;

import com.example.ecommerce.dto.request.customer.CreateCustomerRequest;
import com.example.ecommerce.dto.request.customer.UpdateCustomerRequest;
import com.example.ecommerce.dto.response.CustomerResponse;
import com.example.ecommerce.entity.Customer;
import com.example.ecommerce.entity.User;
import com.example.ecommerce.enums.Role;
import com.example.ecommerce.exception.DataConstraintException;
import com.example.ecommerce.exception.DuplicateResourceException;
import com.example.ecommerce.exception.ResourceNotFoundException;
import com.example.ecommerce.mapper.CustomerMapper;
import com.example.ecommerce.repository.CustomerRepository;
import com.example.ecommerce.repository.OrderRepository;
import com.example.ecommerce.repository.UserRepository;
import com.example.ecommerce.service.CustomerService;
import com.example.ecommerce.service.RefreshTokenService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class CustomerServiceImpl implements CustomerService {

    private final CustomerRepository customerRepository;
    private final CustomerMapper customerMapper;
    private final OrderRepository orderRepository;
    private final UserRepository userRepository;
    private final RefreshTokenService refreshTokenService;
    private final com.example.ecommerce.service.CategoryManagerService categoryManagers;

    @Override
    @Transactional
    public CustomerResponse createCustomer(CreateCustomerRequest request) {
        if (customerRepository.existsByEmail(request.getEmail())) {
            throw new DuplicateResourceException("EMAIL_ALREADY_EXISTS", java.util.Map.of("email", "Email đã tồn tại"));
        }
        Customer customer = customerMapper.toEntity(request);
        Customer savedCustomer = customerRepository.save(customer);
        return customerMapper.toResponse(savedCustomer);
    }

    @Override
    @Transactional
    public CustomerResponse updateCustomer(Long id, UpdateCustomerRequest request) {
        return updateCustomer(id, request, null);
    }

    @Override
    @Transactional
    public CustomerResponse updateCustomer(Long id, UpdateCustomerRequest request, String currentUsername) {
        Customer customer = customerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy khách hàng có ID: " + id));

        User actor = StringUtils.hasText(currentUsername) ? userRepository.findByUsername(currentUsername).orElse(null) : null;
        if (actor != null && actor.getRole() == Role.USER) {
            if (customer.getUser() == null || !customer.getUser().getId().equals(actor.getId())) {
                throw new AccessDeniedException("Bạn không có quyền cập nhật thông tin khách hàng này.");
            }
        }

        if (request.getName() != null) {
            customer.setName(request.getName());
        }
        if (request.getPhone() != null) {
            customer.setPhone(request.getPhone());
        }

        // Chỉ ADMIN mới có quyền thay đổi status (ACTIVE/INACTIVE)
        if (request.getStatus() != null && actor != null && actor.getRole() == Role.ADMIN) {
            customer.setStatus(request.getStatus());
            if (customer.getUser() != null) {
                customer.getUser().setStatus(request.getStatus());
                userRepository.save(customer.getUser());
                refreshTokenService.deleteByUsername(customer.getUser().getUsername());
            }
        }

        Customer updatedCustomer = customerRepository.save(customer);
        return customerMapper.toResponse(updatedCustomer);
    }

    @Override
    @Transactional(readOnly = true)
    public CustomerResponse getCustomerById(Long id) {
        return getCustomerById(id, null);
    }

    @Override
    @Transactional(readOnly = true)
    public CustomerResponse getCustomerById(Long id, String currentUsername) {
        Customer customer = customerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy khách hàng có ID: " + id));

        if (StringUtils.hasText(currentUsername)) {
            User user = userRepository.findByUsername(currentUsername).orElse(null);
            if(user!=null&&user.getRole()==Role.PRODUCT_OWNER&&!categoryManagers.customerVisible(user.getId(),id))throw new AccessDeniedException("Khách hàng không thuộc các đơn được giao cho bạn.");
            if (user != null && user.getRole() == Role.USER) {
                if (customer.getUser() == null || !customer.getUser().getId().equals(user.getId())) {
                    throw new AccessDeniedException("Bạn không có quyền truy cập thông tin khách hàng này.");
                }
            }
        }

        return customerMapper.toResponse(customer);
    }

    @Override
    @Transactional(readOnly = true)
    public CustomerResponse getMyProfile(String username) {
        Customer customer = customerRepository.findByUserUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hồ sơ khách hàng cho tài khoản: " + username));
        return customerMapper.toResponse(customer);
    }

    @Override
    @Transactional
    public CustomerResponse updateMyProfile(UpdateCustomerRequest request, String username) {
        Customer customer = customerRepository.findByUserUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hồ sơ khách hàng cho tài khoản: " + username));

        if (request.getName() != null) {
            customer.setName(request.getName());
        }
        if (request.getPhone() != null) {
            customer.setPhone(request.getPhone());
        }

        Customer savedCustomer = customerRepository.save(customer);
        return customerMapper.toResponse(savedCustomer);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CustomerResponse> getAllCustomers(Pageable pageable) {
        var userId=categoryManagers.currentPO();if(userId!=null)return customerRepository.findAssigned(userId,pageable).map(customerMapper::toResponse);
        return customerRepository.findAll(pageable)
                .map(customerMapper::toResponse);
    }

    @Override
    @Transactional
    public void deleteCustomer(Long id) {
        Customer customer = customerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy khách hàng có ID: " + id));

        if (orderRepository.existsByCustomerId(id)) {
            if ("INACTIVE".equalsIgnoreCase(customer.getStatus())) {
                throw new DataConstraintException("Khách hàng đã ở trạng thái INACTIVE");
            }
            customer.setStatus("INACTIVE");
            if (customer.getUser() != null) {
                customer.getUser().setStatus("INACTIVE");
                userRepository.save(customer.getUser());
                refreshTokenService.deleteByUsername(customer.getUser().getUsername());
            }
            customerRepository.save(customer);
        } else {
            if (customer.getUser() != null) {
                refreshTokenService.deleteByUsername(customer.getUser().getUsername());
                userRepository.delete(customer.getUser());
            }
            customerRepository.delete(customer);
        }
    }
}
