package com.example.ecommerce.mapper;

import com.example.ecommerce.dto.request.product.CreateProductRequest;
import com.example.ecommerce.dto.request.product.UpdateProductRequest;
import com.example.ecommerce.dto.response.ProductResponse;
import com.example.ecommerce.entity.Product;
import org.mapstruct.Mapper;
import org.mapstruct.MappingTarget;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel="spring", unmappedTargetPolicy= ReportingPolicy.IGNORE)
public interface ProductMapper {
    Product toEntity(CreateProductRequest request);
    void updateEntity(@MappingTarget Product product, UpdateProductRequest request);
    ProductResponse toResponse(Product product);
}
