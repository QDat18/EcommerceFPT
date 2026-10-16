package com.example.ecommerce.service;

import com.example.ecommerce.dto.response.ProductAuditResponse;
import com.example.ecommerce.entity.Product;

import java.util.List;

public interface ProductAuditService {
    void logCreate(Product product, String username);

    void logUpdate(Product oldProduct, Product updatedProduct, String username, String oldCategoryName, String newCategoryName);

    void logImageUpload(Product product, String oldImageUrl, String newImageUrl, String username);

    void logDeactivate(Product product, String username);

    void logImport(Product product, String username);

    List<ProductAuditResponse> getAuditHistory(Long productId, String currentUsername);
}
