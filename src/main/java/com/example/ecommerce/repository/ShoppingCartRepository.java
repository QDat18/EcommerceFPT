package com.example.ecommerce.repository;

import com.example.ecommerce.entity.ShoppingCart;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface ShoppingCartRepository extends JpaRepository<ShoppingCart, Long> {
    Optional<ShoppingCart> findByCustomerEmail(String email);
    List<ShoppingCart> findByIsRemindedFalseAndUpdatedAtBefore(LocalDateTime threshold);
}
