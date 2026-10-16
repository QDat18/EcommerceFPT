package com.example.ecommerce.repository;

import com.example.ecommerce.entity.ProductAuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ProductAuditLogRepository extends JpaRepository<ProductAuditLog, Long> {

    @Query("SELECT a FROM ProductAuditLog a WHERE a.product.id = :productId ORDER BY a.createdAt DESC, a.id DESC")
    List<ProductAuditLog> findByProductIdOrderByCreatedAtDesc(@Param("productId") Long productId);
}
