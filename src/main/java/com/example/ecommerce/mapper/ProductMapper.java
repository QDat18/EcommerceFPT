package com.example.ecommerce.mapper;
import com.example.ecommerce.dto.request.product.*;
import com.example.ecommerce.dto.response.ProductResponse;
import com.example.ecommerce.entity.Product;
import org.mapstruct.*;

@Mapper(componentModel="spring", unmappedTargetPolicy=ReportingPolicy.IGNORE)
public interface ProductMapper {
    @Mapping(target="category", ignore=true)
    @Mapping(target="owner", ignore=true)
    Product toEntity(CreateProductRequest request);

    @BeanMapping(nullValuePropertyMappingStrategy=NullValuePropertyMappingStrategy.IGNORE)
    @Mapping(target="category", ignore=true)
    @Mapping(target="owner", ignore=true)
    @Mapping(target="imageUrl", nullValuePropertyMappingStrategy=NullValuePropertyMappingStrategy.SET_TO_NULL)
    void updateEntity(@MappingTarget Product product, UpdateProductRequest request);

    @Mapping(target="categoryId", source="category.id")
    @Mapping(target="categoryName", source="category.name")
    @Mapping(target="categorySlug", source="category.slug")
    @Mapping(target="category", source="category.name")
    @Mapping(target="ownerId", source="owner.id")
    @Mapping(target="ownerUsername", source="owner.username")
    ProductResponse toResponse(Product product);
}
