package com.example.ecommerce.service;

import com.example.ecommerce.dto.request.product.UpdateProductRequest;
import com.example.ecommerce.dto.response.ProductResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
@RequiredArgsConstructor
public class ProductImageUpdateService {
    private final ProductService products;
    private final ProductImageStorage images;

    public ProductResponse upload(Long id, MultipartFile image, String username) {
        // Reject unknown products before making a request to the storage provider.
        products.getProductById(id);
        products.requireManagement(id,username);
        CloudinaryImageClient.UploadedImage uploaded = images.store(image);
        try {
            return products.updateProductImage(id, uploaded.url(), username);
        } catch (RuntimeException failure) {
            images.delete(uploaded);
            throw failure;
        }
    }

    // ProductService commits its transaction before returning; failed updates remove the new file.
    public ProductResponse update(Long id, UpdateProductRequest request, MultipartFile image, String username) {
        ProductResponse current = products.getProductById(id);
        products.requireManagement(id,username);
        if (image == null) {
            if (request.getImageUrl() == null) request.setImageUrl(current.getImageUrl());
            return products.updateProduct(id, request, username);
        }
        CloudinaryImageClient.UploadedImage uploaded = images.store(image);
        request.setImageUrl(uploaded.url());
        try {
            return products.updateProduct(id, request, username);
        } catch (RuntimeException failure) {
            images.delete(uploaded);
            throw failure;
        }
    }
}
