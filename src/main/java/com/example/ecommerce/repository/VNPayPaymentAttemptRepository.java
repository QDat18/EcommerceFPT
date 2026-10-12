package com.example.ecommerce.repository;

import com.example.ecommerce.entity.VNPayPaymentAttempt;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface VNPayPaymentAttemptRepository extends JpaRepository<VNPayPaymentAttempt, Long> {
    java.util.List<VNPayPaymentAttempt> findByOrderIdAndStatus(Long orderId,String status);
    @Query("select p.order.id from VNPayPaymentAttempt p where p.txnRef = :txnRef")
    Optional<Long> findOrderIdByTxnRef(@Param("txnRef") String txnRef);

    Optional<VNPayPaymentAttempt> findByTxnRef(String txnRef);
    boolean existsByTransactionNo(String transactionNo);
}
