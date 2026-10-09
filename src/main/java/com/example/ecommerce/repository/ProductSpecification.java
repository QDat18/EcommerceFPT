package com.example.ecommerce.repository;

import com.example.ecommerce.entity.Product;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;

public class ProductSpecification {
    // PostgreSQL translate removes trailing combining marks when no replacement is provided.
    static final String VIETNAMESE_ACCENTS = "àáạảãâầấậẩẫăằắặẳẵèéẹẻẽêềếệểễìíịỉĩòóọỏõôồốộổỗơờớợởỡùúụủũưừứựửữỳýỵỷỹđ";
    static final String ASCII_LETTERS = "a".repeat(17) + "e".repeat(11) + "i".repeat(5)
            + "o".repeat(17) + "u".repeat(11) + "y".repeat(5) + "d";
    static final String COMBINING_MARKS = "\u0300\u0301\u0303\u0309\u0323\u0302\u0306\u031b";

    static String normalizeKeyword(String keyword) {
        return Normalizer.normalize(keyword.trim().toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "").replace('đ', 'd');
    }

    public static Specification<Product> hasKeyword(String keyword) {
        return (root, query, criteriaBuilder) -> {
            if (keyword == null || keyword.trim().isEmpty()) {
                return criteriaBuilder.conjunction();
            }
            String searchPattern = "%" + normalizeKeyword(keyword) + "%";
            var normalizedName = criteriaBuilder.function("translate", String.class,
                    criteriaBuilder.lower(root.get("name")),
                    criteriaBuilder.literal(VIETNAMESE_ACCENTS + COMBINING_MARKS),
                    criteriaBuilder.literal(ASCII_LETTERS));
            return criteriaBuilder.like(normalizedName, searchPattern);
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


    public static Specification<Product> inCategoryIds(List<Long> categoryIds) {
        return (root, query, cb) -> root.get("category").get("id").in(categoryIds);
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
