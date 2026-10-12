package com.example.ecommerce.repository;

import com.example.ecommerce.entity.Order;
import com.example.ecommerce.enums.OrderStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface OrderRepository extends JpaRepository<Order, Long>, JpaSpecificationExecutor<Order> {

    @Query(value="select distinct o from Order o where (:status is null or o.status=:status) and (:customerId is null or o.customer.id=:customerId) and o.id in (select g.orderId from OrderCategoryApprovalScope g where g.assignedUserId=:userId)")
    Page<Order> findAssigned(@Param("userId") Long userId,@Param("status") OrderStatus status,@Param("customerId") Long customerId,Pageable pageable);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from Order o where o.id = :id")
    Optional<Order> findForPayment(@Param("id") Long id);

    @Override
    @EntityGraph(attributePaths = {"customer", "items", "items.product"})
    Optional<Order> findById(Long id);

    @EntityGraph(attributePaths = {"customer"})
    Page<Order> findByCustomerId(Long customerId, Pageable pageable);

    @EntityGraph(attributePaths = {"customer"})
    Page<Order> findByStatus(OrderStatus status, Pageable pageable);

    @EntityGraph(attributePaths = {"customer"})
    Page<Order> findByCustomerIdAndStatus(Long customerId, OrderStatus status, Pageable pageable);

    @Override
    @EntityGraph(attributePaths = {"customer"})
    Page<Order> findAll(Specification<Order> spec, Pageable pageable);

    boolean existsByCustomerId(Long customerId);

    // JPQL quet don hang qua han theo tung Batch / Pagination
    @EntityGraph(attributePaths = {"customer", "items", "items.product"})
    @Query("SELECT o FROM Order o WHERE o.status = :status AND o.createdAt < :cutoffTime")
    Page<Order> findByStatusAndTime(
            @Param("status") OrderStatus status,
            @Param("cutoffTime") LocalDateTime cutoffTime,
            Pageable pageable
    );

    // JPQL quét đơn hàng quá hạn cho nhiều trạng thái (PENDING, RETURNED) kèm EntityGraph chống N+1
    @EntityGraph(attributePaths = {"customer", "items", "items.product"})
    @Query("SELECT o FROM Order o WHERE o.status IN (:statuses) AND COALESCE(o.updatedAt, o.createdAt) < :cutoffTime")
    Page<Order> findByStatusesAndTime(
            @Param("statuses") List<OrderStatus> statuses,
            @Param("cutoffTime") LocalDateTime cutoffTime,
            Pageable pageable
    );
}
