package com.example.ecommerce.service;

import com.example.ecommerce.dto.request.product.UpdateProductRequest;
import com.example.ecommerce.dto.response.ProductResponse;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class ProductImageUpdateServiceTest {
    @Test void unknownProductDoesNotUpload() {
        ProductService products = mock(ProductService.class);
        ProductImageStorage images = mock(ProductImageStorage.class);
        when(products.getProductById(999L)).thenThrow(new com.example.ecommerce.exception.ResourceNotFoundException("Missing"));
        assertThatThrownBy(() -> new ProductImageUpdateService(products, images).upload(999L, new MockMultipartFile("file", new byte[]{1}), "admin"))
                .isInstanceOf(com.example.ecommerce.exception.ResourceNotFoundException.class);
        verifyNoInteractions(images);
    }

    @Test void imageOnlyUpdateFailureCleansUpUpload() {
        ProductService products = mock(ProductService.class);
        ProductImageStorage images = mock(ProductImageStorage.class);
        var file = new MockMultipartFile("file", new byte[]{1});
        var uploaded = new CloudinaryImageClient.UploadedImage("https://res.cloudinary.com/demo/new.png", "new");
        when(images.store(file)).thenReturn(uploaded);
        when(products.updateProductImage(10L, uploaded.url(), "admin")).thenThrow(new IllegalStateException("DB failed"));
        assertThatThrownBy(() -> new ProductImageUpdateService(products, images).upload(10L, file, "admin"))
                .isInstanceOf(IllegalStateException.class);
        verify(images).delete(uploaded);
        verify(products, never()).updateProduct(anyLong(), any(), anyString());
    }
    @Test void failedUpdateRemovesNewFile() {
        ProductService products = mock(ProductService.class);
        ProductImageStorage images = mock(ProductImageStorage.class);
        var request = new UpdateProductRequest();
        var file = new MockMultipartFile("image", new byte[]{1});
        when(products.getProductById(10L)).thenReturn(ProductResponse.builder().id(10L).build());
        var uploaded = new CloudinaryImageClient.UploadedImage("https://res.cloudinary.com/demo/new.png", "ecommerce/products/new");
        when(images.store(file)).thenReturn(uploaded);
        when(products.updateProduct(10L, request, "admin")).thenThrow(new IllegalStateException("DB failed"));
        assertThatThrownBy(() -> new ProductImageUpdateService(products, images).update(10L, request, file, "admin"))
                .isInstanceOf(IllegalStateException.class);
        verify(images).delete(uploaded);
    }

    @Test void multipartWithoutImagePreservesCurrentImage() {
        ProductService products = mock(ProductService.class);
        ProductImageStorage images = mock(ProductImageStorage.class);
        var request = new UpdateProductRequest();
        when(products.getProductById(10L)).thenReturn(ProductResponse.builder().imageUrl("/api/product-images/old.png").build());
        new ProductImageUpdateService(products, images).update(10L, request, null, "admin");
        assertThat(request.getImageUrl()).isEqualTo("/api/product-images/old.png");
        verify(products).updateProduct(10L, request, "admin");
        verifyNoInteractions(images);
    }
}
