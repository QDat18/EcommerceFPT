package com.example.ecommerce.repository;

import com.example.ecommerce.entity.Product;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

@Repository
public interface ProductRepository  extends JpaRepository<Product, Long>, JpaSpecificationExecutor<Product> {
    // tim kiem khong phan biet hoa thuong
    Page<Product> findByNameContainingIgnoreCase(String keyword, Pageable pageable);

    // loc theo status
    Page<Product> findByStatus(String status, Pageable pageable);

    // Gợi ý sản phẩm tương tự
    java.util.List<Product> findTop5ByCategory_IdAndIdNotAndStatus(Long categoryId, Long id, String status);
}
