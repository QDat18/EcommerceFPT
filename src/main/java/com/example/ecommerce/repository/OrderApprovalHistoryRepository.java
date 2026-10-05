package com.example.ecommerce.repository;

import com.example.ecommerce.entity.OrderApprovalHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface OrderApprovalHistoryRepository extends JpaRepository<OrderApprovalHistory, Long> {
    List<OrderApprovalHistory> findByOrderIdOrderByCreatedAtDesc(Long orderId);
}
