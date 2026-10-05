package com.example.ecommerce.enums;

import com.example.ecommerce.exception.DataConstraintException;

import java.util.List;

public final class ProductCategories {
    public static final String OTHER = "Khác";
    public static final List<String> VALUES = List.of(
            "Áo thun basic nam", "Áo polo nam", "Áo sơ mi nam Oxford", "Áo sơ mi nữ",
            "Quần jeans nam", "Quần jeans nữ", "Quần short nam", "Chân váy nữ",
            "Áo hoodie unisex", "Áo khoác unisex", OTHER
    );

    private ProductCategories() {}

    public static String normalize(String category) {
        if (category == null || category.isBlank()) return OTHER;
        String value = category.trim();
        if (!VALUES.contains(value)) throw new DataConstraintException("Danh muc san pham khong hop le: " + value);
        return value;
    }
}
