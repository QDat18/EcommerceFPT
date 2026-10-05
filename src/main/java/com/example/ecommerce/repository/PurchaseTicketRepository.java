package com.example.ecommerce.repository;

import com.example.ecommerce.entity.PurchaseTicket;
import com.example.ecommerce.enums.TicketStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PurchaseTicketRepository extends JpaRepository<PurchaseTicket, Long> {
    Page<PurchaseTicket> findByStatus(TicketStatus status, Pageable pageable);
    Page<PurchaseTicket> findByProductOwnerId(Long productOwnerId, Pageable pageable);
    Page<PurchaseTicket> findByProductOwnerIdAndStatus(Long productOwnerId, TicketStatus status, Pageable pageable);
    List<PurchaseTicket> findByOrderId(Long orderId);
    List<PurchaseTicket> findByOrderIdAndStatus(Long orderId, TicketStatus status);
}
