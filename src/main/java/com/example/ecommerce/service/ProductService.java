package com.example.ecommerce.service;

import com.example.ecommerce.dto.request.product.CreateProductRequest;
import com.example.ecommerce.dto.request.product.UpdateProductRequest;
import com.example.ecommerce.dto.response.ProductResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.util.List;

public interface ProductService {
    ProductResponse createProduct(CreateProductRequest request);
    ProductResponse createProduct(CreateProductRequest request, String currentUsername);

    ProductResponse updateProduct(Long id, UpdateProductRequest request);
    ProductResponse updateProduct(Long id, UpdateProductRequest request, String currentUsername);

    ProductResponse getProductById(Long id);
    ProductResponse updateProductImage(Long id, String imageUrl, String currentUsername);
    void requireManagement(Long id,String currentUsername);
    Page<ProductResponse> managedProducts(String keyword,String status,Long categoryId,Pageable pageable);
    List<ProductResponse> getSimilarProducts(Long id);
    List<ProductResponse> getFrequentlyBoughtTogether(Long id);
    Page<ProductResponse> getAllProducts(Pageable pageable);

    void deleteProduct(Long id);
    void deleteProduct(Long id, String currentUsername);

    @Transactional(readOnly = true)
    Page<ProductResponse> searchProducts(String keyword, String status, List<Long> categoryIds,
                                         BigDecimal minPrice, BigDecimal maxPrice, Boolean inStock, Pageable pageable);
}
