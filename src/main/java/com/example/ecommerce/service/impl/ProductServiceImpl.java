package com.example.ecommerce.service.impl;

import com.example.ecommerce.dto.request.product.CreateProductRequest;
import com.example.ecommerce.dto.request.product.UpdateProductRequest;
import com.example.ecommerce.dto.response.ProductResponse;
import com.example.ecommerce.entity.Product;
import com.example.ecommerce.entity.User;
import com.example.ecommerce.enums.Role;
import com.example.ecommerce.service.CategoryService;
import com.example.ecommerce.exception.DataConstraintException;
import com.example.ecommerce.exception.ResourceNotFoundException;
import com.example.ecommerce.mapper.ProductMapper;
import com.example.ecommerce.repository.OrderItemRepository;
import com.example.ecommerce.repository.ProductRepository;
import com.example.ecommerce.repository.ProductSpecification;
import com.example.ecommerce.repository.UserRepository;
import com.example.ecommerce.service.ProductService;
import com.example.ecommerce.service.ProductAuditService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ProductServiceImpl implements ProductService {
    private final ProductRepository productRepository;
    private final ProductMapper productMapper;
    private final CategoryService categoryService;
    private final OrderItemRepository orderItemRepository;
    private final UserRepository userRepository;
    private final com.example.ecommerce.service.CategoryManagerService categoryManagers;
    private final ProductAuditService productAuditService;

    @Override
    @Transactional
    public ProductResponse createProduct(CreateProductRequest request) {
        return createProduct(request, null);
    }

    @Override
    @Transactional
    public ProductResponse createProduct(CreateProductRequest request, String currentUsername) {
        Product product = productMapper.toEntity(request);
        if (product.getStatus() == null) {
            product.setStatus("ACTIVE");
        }
        product.setCategory(categoryService.requireAssignable(request.getCategoryId()));
        product.setName(request.getName().trim());

        User actor = StringUtils.hasText(currentUsername)
                ? userRepository.findByUsername(currentUsername).orElse(null)
                : null;
        User owner = null;
        if (actor != null && actor.getRole() == Role.PRODUCT_OWNER) {
            if(!categoryManagers.manages(actor.getId(),request.getCategoryId()))throw new AccessDeniedException("Danh mục không thuộc phạm vi quản lý của bạn.");
            if (request.getOwnerId() != null && !request.getOwnerId().equals(actor.getId())) {
                throw new AccessDeniedException("Product Owner chỉ được tạo sản phẩm thuộc quyền quản lý của chính mình.");
            }
            owner = actor;
        } else if (request.getOwnerId() != null) {
            owner = userRepository.findById(request.getOwnerId())
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy Product Owner có ID: " + request.getOwnerId()));
            if (owner.getRole() != Role.PRODUCT_OWNER) {
                throw new DataConstraintException("Tài khoản được gán owner phải có vai trò PRODUCT_OWNER.");
            }
        }
        product.setOwner(owner);

        Product savedProduct = productRepository.save(product);
        if (productAuditService != null) {
            productAuditService.logCreate(savedProduct, currentUsername);
        }
        return productMapper.toResponse(savedProduct);
    }

    @Override
    @Transactional
    public ProductResponse updateProduct(Long id, UpdateProductRequest request) {
        return updateProduct(id, request, null);
    }

    @Override
    @Transactional
    public ProductResponse updateProduct(Long id, UpdateProductRequest request, String currentUsername) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy sản phẩm có ID: " + id));

        validateProductOwnership(product, currentUsername);

        Product oldProduct = Product.builder()
                .id(product.getId())
                .name(product.getName())
                .price(product.getPrice())
                .stock(product.getStock())
                .status(product.getStatus())
                .category(product.getCategory())
                .imageUrl(product.getImageUrl())
                .build();
        String oldCatName = product.getCategory() != null ? product.getCategory().getName() : null;

        if (request.getCategoryId() != null) {
            var actor=userRepository.findByUsername(currentUsername==null?"":currentUsername).orElse(null);
            if(actor!=null&&actor.getRole()==Role.PRODUCT_OWNER&&!categoryManagers.manages(actor.getId(),request.getCategoryId()))throw new AccessDeniedException("Không được chuyển sản phẩm sang danh mục ngoài phạm vi quản lý.");
            product.setCategory(categoryService.requireAssignable(request.getCategoryId()));
        }
        productMapper.updateEntity(product, request);
        product.setName(request.getName().trim());
        if (request.getOwnerId() != null) {
            User actor = userRepository.findByUsername(currentUsername).orElse(null);
            if (actor == null || actor.getRole() != Role.ADMIN) {
                if (actor == null || !request.getOwnerId().equals(actor.getId())) {
                    throw new AccessDeniedException("Chỉ Admin được thay đổi Product Owner của sản phẩm.");
                }
            }
            User newOwner = userRepository.findById(request.getOwnerId())
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy Product Owner có ID: " + request.getOwnerId()));
            if (newOwner.getRole() != Role.PRODUCT_OWNER) {
                throw new DataConstraintException("Tài khoản được gán owner phải có vai trò PRODUCT_OWNER.");
            }
            product.setOwner(newOwner);
        }
        Product updatedProduct = productRepository.save(product);
        String newCatName = updatedProduct.getCategory() != null ? updatedProduct.getCategory().getName() : null;
        if (productAuditService != null) {
            productAuditService.logUpdate(oldProduct, updatedProduct, currentUsername, oldCatName, newCatName);
        }
        return productMapper.toResponse(updatedProduct);
    }

    @Override
    @Transactional(readOnly = true)
    public ProductResponse getProductById(Long id) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy sản phẩm có ID: " + id));
        return productMapper.toResponse(product);
    }

    @Override
    @Transactional
    public ProductResponse updateProductImage(Long id, String imageUrl, String currentUsername) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy sản phẩm có ID: " + id));
        validateProductOwnership(product, currentUsername);
        String oldImageUrl = product.getImageUrl();
        product.setImageUrl(imageUrl);
        Product savedProduct = productRepository.saveAndFlush(product);
        if (productAuditService != null) {
            productAuditService.logImageUpload(savedProduct, oldImageUrl, imageUrl, currentUsername);
        }
        return productMapper.toResponse(savedProduct);
    }

    @Override @Transactional(readOnly=true)
    public void requireManagement(Long id,String currentUsername){validateProductOwnership(productRepository.findById(id).orElseThrow(()->new ResourceNotFoundException("Không tìm thấy sản phẩm.")),currentUsername);}

    @Override
    @Transactional(readOnly = true)
    public List<ProductResponse> getSimilarProducts(Long id) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy sản phẩm có ID: " + id));

        if (product.getCategory() == null) return List.of();
        return productRepository.findTop5ByCategory_IdAndIdNotAndStatus(product.getCategory().getId(), id, "ACTIVE")
                .stream()
                .map(productMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductResponse> getFrequentlyBoughtTogether(Long id) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy sản phẩm có ID: " + id));

        List<Long> frequentIds = orderItemRepository.findFrequentlyBoughtWithProductId(id, org.springframework.data.domain.PageRequest.of(0, 4));
        if (frequentIds.isEmpty()) {
            return getSimilarProducts(id);
        }

        List<Product> products = productRepository.findAllById(frequentIds);
        return products.stream()
                .filter(p -> "ACTIVE".equalsIgnoreCase(p.getStatus()))
                .map(productMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ProductResponse> getAllProducts(Pageable pageable) {
        return productRepository.findAll(pageable)
                .map(productMapper::toResponse);
    }

    @Override
    @Transactional
    public void deleteProduct(Long id) {
        deleteProduct(id, null);
    }

    @Override
    @Transactional
    public void deleteProduct(Long id, String currentUsername) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy sản phẩm có ID: " + id));

        validateProductOwnership(product, currentUsername);

        if (orderItemRepository.existsByProductId(id)) {
            throw new DataConstraintException("Không thể xóa sản phẩm này vì đã xuất hiện trong đơn hàng của hệ thống.");
        }
        product.setStatus("INACTIVE");
        productRepository.save(product);
        if (productAuditService != null) {
            productAuditService.logDeactivate(product, currentUsername);
        }
    }

    @Transactional(readOnly = true)
    @Override
    public Page<ProductResponse> searchProducts(String keyword, String status, List<Long> categoryIds,
                                                 BigDecimal minPrice, BigDecimal maxPrice,
                                                 Boolean inStock, Pageable pageable) {
        if (minPrice != null && minPrice.signum() < 0 || maxPrice != null && maxPrice.signum() < 0
                || minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0) {
            throw new DataConstraintException("Khoang gia khong hop le.");
        }
        Specification<Product> spec = (root, query, criteriaBuilder) -> criteriaBuilder.conjunction();

        if (keyword != null && !keyword.trim().isEmpty()) {
            spec = spec.and(ProductSpecification.hasKeyword(keyword));
        }
        if (status != null && !status.trim().isEmpty()) {
            spec = spec.and(ProductSpecification.hasStatus(status));
        }
        List<Long> selected = categoryService.validateFilter(categoryIds);
        if (!selected.isEmpty()) spec = spec.and(ProductSpecification.inCategoryIds(selected));
        if (minPrice != null) spec = spec.and(ProductSpecification.priceAtLeast(minPrice));
        if (maxPrice != null) spec = spec.and(ProductSpecification.priceAtMost(maxPrice));
        if (Boolean.TRUE.equals(inStock)) spec = spec.and(ProductSpecification.inStock());
        return productRepository.findAll(spec, pageable)
                .map(productMapper::toResponse);
    }

    private void validateProductOwnership(Product product, String currentUsername) {
        if (!StringUtils.hasText(currentUsername)) {
            return;
        }
        User user = userRepository.findByUsername(currentUsername).orElse(null);
        if (user != null && user.getRole() == Role.PRODUCT_OWNER) {
            if (!categoryManagers.manages(user.getId(),product.getCategory()==null?null:product.getCategory().getId())) {
                throw new AccessDeniedException("Bạn không được phân công quản lý danh mục của sản phẩm.");
            }
        }
    }
    @Override @Transactional(readOnly=true)
    public Page<ProductResponse> managedProducts(String keyword,String status,Long categoryId,Pageable pageable){
        var userId=categoryManagers.currentPO();List<Long> ids=userId==null?null:categoryManagers.categoryIds(userId);
        if(categoryId!=null){if(userId!=null&&!ids.contains(categoryId))throw new AccessDeniedException("Danh mục ngoài phạm vi được giao.");ids=List.of(categoryId);}
        if(userId!=null&&ids.isEmpty())return Page.empty(pageable);
        return searchProducts(keyword,status,ids,null,null,null,pageable);
    }
}
