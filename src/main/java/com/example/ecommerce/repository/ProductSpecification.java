package com.example.ecommerce.repository;

import com.example.ecommerce.entity.Product;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.util.List;

public class ProductSpecification {
    public static Specification<Product> hasKeyword(String keyword) {
        return (root, query, criteriaBuilder) -> {
            if (keyword == null || keyword.trim().isEmpty()) {
                return criteriaBuilder.conjunction();
            }
            String searchPattern = "%" + keyword.toLowerCase().trim() + "%";
            return criteriaBuilder.like(criteriaBuilder.lower(root.get("name")), searchPattern);
        };
    }

    public static Specification<Product> hasStatus(String status) {
        return (root, query, criteriaBuilder) -> {
            if (status == null || status.trim().isEmpty()) {
                return criteriaBuilder.conjunction();
            }
            return criteriaBuilder.equal(root.get("status"), status.trim());
        };
    }


    public static Specification<Product> inCategories(List<String> categories) {
        return (root, query, cb) -> root.get("category").in(categories);
    }

    public static Specification<Product> priceAtLeast(BigDecimal value) {
        return (root, query, cb) -> cb.greaterThanOrEqualTo(root.get("price"), value);
    }

    public static Specification<Product> priceAtMost(BigDecimal value) {
        return (root, query, cb) -> cb.lessThanOrEqualTo(root.get("price"), value);
    }

    public static Specification<Product> inStock() {
        return (root, query, cb) -> cb.greaterThan(root.get("stock"), 0);
    }
}
