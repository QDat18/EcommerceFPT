package com.example.ecommerce.service;

import com.example.ecommerce.dto.request.product.*;
import com.example.ecommerce.entity.*;
import com.example.ecommerce.mapper.ProductMapper;
import com.example.ecommerce.repository.*;
import com.example.ecommerce.service.impl.ProductServiceImpl;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.springframework.mock.web.MockMultipartFile;
import com.example.ecommerce.enums.Role;
import java.math.BigDecimal;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class ProductCategoryTest {
    private final ProductRepository products = mock(ProductRepository.class);
    private final CategoryService categories = mock(CategoryService.class);
    private final UserRepository users = mock(UserRepository.class);
    private final ProductMapper mapper = Mappers.getMapper(ProductMapper.class);
    private final CategoryManagerService managers = mock(CategoryManagerService.class);
    private final ProductAuditService auditService = mock(ProductAuditService.class);
    private final ProductServiceImpl service = new ProductServiceImpl(products, mapper, categories, mock(OrderItemRepository.class), users, managers, auditService);
    @Test void adminManagedListOmitsCategoryFilterInsteadOfSendingEmptyIds() {
        when(managers.currentPO()).thenReturn(null);
        when(categories.validateFilter(null)).thenReturn(List.of());
        when(products.findAll(any(org.springframework.data.jpa.domain.Specification.class),any(org.springframework.data.domain.Pageable.class))).thenReturn(org.springframework.data.domain.Page.empty());
        service.managedProducts(null,null,null,org.springframework.data.domain.PageRequest.of(0,20));
        verify(categories).validateFilter(null);
    }
    @Test void unassignedOwnerGetsEmptyPageWithoutPublicSearch() {
        when(managers.currentPO()).thenReturn(3L);when(managers.categoryIds(3L)).thenReturn(List.of());
        assertThat(service.managedProducts(null,null,null,org.springframework.data.domain.PageRequest.of(0,20)).isEmpty()).isTrue();
        verifyNoInteractions(categories,products);
    }
    @Test void ownerCannotFilterForeignCategory() {
        when(managers.currentPO()).thenReturn(3L);when(managers.categoryIds(3L)).thenReturn(List.of(1L));
        assertThatThrownBy(()->service.managedProducts(null,null,2L,org.springframework.data.domain.PageRequest.of(0,20))).isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
        verifyNoInteractions(categories,products);
    }
    @Test void createResolvesCategoryAndResponseHasIdsLabelsAndOwner() {
        var category=Category.builder().id(1L).name("iPhone").slug("iphone").build();
        var request=new CreateProductRequest();request.setName(" iPhone Test ");request.setCategoryId(1L);request.setPrice(BigDecimal.TEN);request.setStock(1);request.setOwnerId(3L);
        when(categories.requireAssignable(1L)).thenReturn(category);
        when(users.findById(3L)).thenReturn(Optional.of(User.builder().id(3L).username("owner").role(Role.PRODUCT_OWNER).build()));
        when(products.save(any())).thenAnswer(call -> call.getArgument(0));
        var response=service.createProduct(request);
        assertThat(response.getCategoryId()).isEqualTo(1L);assertThat(response.getCategoryName()).isEqualTo("iPhone");
        assertThat(response.getCategorySlug()).isEqualTo("iphone");assertThat(response.getCategory()).isEqualTo("iPhone");
        assertThat(response.getOwnerId()).isEqualTo(3L);assertThat(response.getOwnerUsername()).isEqualTo("owner");
        assertThat(response.getName()).isEqualTo("iPhone Test");
    }
    @Test void omittedUpdateKeepsCategoryPriceStockAndStatusButClearsJsonImage() {
        var category=Category.builder().id(5L).name("AirPods").slug("airpods").build();
        var product=Product.builder().id(30L).category(category).price(BigDecimal.TEN).stock(4).status("ACTIVE").imageUrl("old.jpg").build();
        when(products.findById(30L)).thenReturn(Optional.of(product));when(products.save(any())).thenAnswer(c->c.getArgument(0));
        var request=new UpdateProductRequest();request.setName("AirPods Pro 2");
        var response=service.updateProduct(30L,request);
        assertThat(response.getCategoryId()).isEqualTo(5L);assertThat(response.getPrice()).isEqualTo(BigDecimal.TEN);
        assertThat(response.getStock()).isEqualTo(4);assertThat(response.getStatus()).isEqualTo("ACTIVE");assertThat(response.getImageUrl()).isNull();
        verifyNoInteractions(categories);
    }
    @Test void similarUsesCategoryIdAndUnclassifiedDoesNotGroupAllNullProducts() {
        when(products.findById(10L)).thenReturn(Optional.of(Product.builder().id(10L).category(Category.builder().id(1L).build()).build()));
        when(products.findTop5ByCategory_IdAndIdNotAndStatus(1L,10L,"ACTIVE")).thenReturn(List.of());
        service.getSimilarProducts(10L);verify(products).findTop5ByCategory_IdAndIdNotAndStatus(1L,10L,"ACTIVE");
        when(products.findById(20L)).thenReturn(Optional.of(Product.builder().id(20L).build()));
        assertThat(service.getSimilarProducts(20L)).isEmpty();
    }
    @Test void validationRequiresCategoryAndRejectsLegacyLabelAndInvalidPrice() {
        try(var factory=Validation.buildDefaultValidatorFactory()) {
            var validator=factory.getValidator();var request=new CreateProductRequest();request.setName("iPhone");request.setStock(1);request.setPrice(BigDecimal.TEN);
            assertThat(validator.validate(request)).anyMatch(v->v.getPropertyPath().toString().equals("categoryId"));
            request.setCategoryId(1L);assertThat(validator.validate(request)).isEmpty();
            request.setCategory("Áo polo nam");assertThat(validator.validate(request)).anyMatch(v->v.getPropertyPath().toString().equals("category"));
            request.setCategory(null);request.setPrice(new BigDecimal("1.001"));assertThat(validator.validate(request)).anyMatch(v->v.getPropertyPath().toString().equals("price"));
        }
    }
    @Test void csvUsesSelectedCategoryWithoutChangingHeader() {
        var category=Category.builder().id(1L).build();when(categories.requireAssignable(1L)).thenReturn(category);
        when(users.findByUsername("admin")).thenReturn(Optional.of(User.builder().role(Role.ADMIN).build()));
        var file=new MockMultipartFile("file","sample.csv","text/csv","name,price,stock,status\niPhone Test,100,1,ACTIVE\n".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        var result=new ProductImportService(products,users,categories,mock(CategoryManagerService.class),mock(ProductAuditService.class)).importProductsFromCsv(file,"admin",1L);
        assertThat(result.getSuccess()).isEqualTo(1);
        verify(products).saveAll(argThat(batch->{var p=batch.iterator().next();return p.getCategory()==category;}));
    }
}
