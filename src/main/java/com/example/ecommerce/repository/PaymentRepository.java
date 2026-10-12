package com.example.ecommerce.repository;

import com.example.ecommerce.entity.Payment;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.time.Instant;
import java.util.*;

public interface PaymentRepository extends JpaRepository<Payment,Long> {
    Optional<Payment> findFirstByOrderIdOrderByIdDesc(Long orderId);
    List<Payment> findByOrderIdAndStatus(Long orderId,String status);
    @Query("select p.order.id from Payment p where p.id=:id") Optional<Long> findOrderId(@Param("id") Long id);
    @Query("select p.id from Payment p where p.status='PENDING' and p.order.status=com.example.ecommerce.enums.OrderStatus.AWAITING_PAYMENT and p.expiresAt<=:now order by p.id")
    List<Long> findExpired(@Param("now") Instant now, org.springframework.data.domain.Pageable pageable);
}
