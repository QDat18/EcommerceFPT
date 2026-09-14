package com.example.ecommerce.repository;

import com.example.ecommerce.entity.Order;
import com.example.ecommerce.enums.OrderStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.time.LocalDateTime;

@Repository
public interface OrderRepository extends JpaRepository<Order, Long>, JpaSpecificationExecutor<Order> {
    // lay danh sach don hang cua 1 user
    Page<Order> findByCustomerId(Long customerId, Pageable pageable);

    // loc theo status
    Page<Order> findByStatus(OrderStatus status, Pageable pageable);
    Page<Order> findByCustomerIdAndStatus(Long customerId, OrderStatus status, Pageable pageable);

    boolean existsByCustomerId(Long customerId);

    // JPQL quet don hang qua han theo tung Batch / Pagination
    @Query("SELECT o FROM Order o WHERE o.status = :status AND o.createdAt < :cutoffTime")
    Page<Order> findByStatusAndTime(
            @Param("status") OrderStatus status,
            @Param("cutoffTime") LocalDateTime cutoffTime,
            Pageable pageable
    );
}
