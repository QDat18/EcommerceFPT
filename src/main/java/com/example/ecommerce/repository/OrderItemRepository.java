package com.example.ecommerce.repository;

import com.example.ecommerce.entity.OrderItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {
    boolean existsByProductId(Long productId);

    @org.springframework.data.jpa.repository.Query("""
        SELECT oi2.product.id FROM OrderItem oi1
        JOIN OrderItem oi2 ON oi1.order.id = oi2.order.id
        WHERE oi1.product.id = :productId AND oi2.product.id != :productId
        GROUP BY oi2.product.id
        ORDER BY COUNT(oi2.product.id) DESC
    """)
    java.util.List<Long> findFrequentlyBoughtWithProductId(Long productId, org.springframework.data.domain.Pageable pageable);
}
