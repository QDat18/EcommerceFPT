package com.example.ecommerce.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import com.example.ecommerce.entity.Customer;

import java.util.Optional;

@Repository
public interface CustomerRepository extends JpaRepository<Customer, Long> {
    @org.springframework.data.jpa.repository.Query("select c from Customer c where c.id in (select o.customer.id from Order o where o.id in (select g.orderId from OrderCategoryApprovalScope g where g.assignedUserId=:userId))")
    org.springframework.data.domain.Page<Customer> findAssigned(@org.springframework.data.repository.query.Param("userId") Long userId,org.springframework.data.domain.Pageable pageable);
    boolean existsByEmail(String email);

    Optional<Customer> findByUserId(Long userId);

    Optional<Customer> findByUserUsername(String username);

    boolean existsByUserId(Long userId);
}
