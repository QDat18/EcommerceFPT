package com.example.ecommerce.service;

import com.example.ecommerce.dto.request.customer.UpdateCustomerRequest;
import com.example.ecommerce.dto.request.product.UpdateProductRequest;
import com.example.ecommerce.dto.request.user.RefreshTokenRequest;
import com.example.ecommerce.entity.Customer;
import com.example.ecommerce.entity.Product;
import com.example.ecommerce.entity.User;
import com.example.ecommerce.enums.Role;
import com.example.ecommerce.exception.TokenRefreshException;
import com.example.ecommerce.mapper.CustomerMapper;
import com.example.ecommerce.mapper.ProductMapper;
import com.example.ecommerce.repository.*;
import com.example.ecommerce.service.impl.CustomerServiceImpl;
import com.example.ecommerce.service.impl.ProductServiceImpl;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SecurityServiceTest {
    @Test
    void userCannotReadAnotherCustomersProfile() {
        CustomerRepository customers = mock(CustomerRepository.class);
        UserRepository users = mock(UserRepository.class);
        CustomerMapper mapper = mock(CustomerMapper.class);
        CustomerServiceImpl service = new CustomerServiceImpl(customers, mapper,
                mock(OrderRepository.class), users, mock(RefreshTokenService.class), mock(CategoryManagerService.class));
        User alice = User.builder().id(1L).username("alice").role(Role.USER).build();
        User bob = User.builder().id(2L).username("bob").role(Role.USER).build();
        when(users.findByUsername("alice")).thenReturn(Optional.of(alice));
        when(customers.findById(2L)).thenReturn(Optional.of(Customer.builder().id(2L).user(bob).build()));
        assertThrows(AccessDeniedException.class, () -> service.getCustomerById(2L, "alice"));
        verifyNoInteractions(mapper);
    }

    @Test
    void userCanReadOwnProfile() {
        CustomerRepository customers = mock(CustomerRepository.class);
        UserRepository users = mock(UserRepository.class);
        CustomerMapper mapper = mock(CustomerMapper.class);
        CustomerServiceImpl service = new CustomerServiceImpl(customers, mapper,
                mock(OrderRepository.class), users, mock(RefreshTokenService.class), mock(CategoryManagerService.class));
        User alice = User.builder().id(1L).username("alice").role(Role.USER).build();
        Customer customer = Customer.builder().id(1L).user(alice).build();
        when(users.findByUsername("alice")).thenReturn(Optional.of(alice));
        when(customers.findById(1L)).thenReturn(Optional.of(customer));
        service.getCustomerById(1L, "alice");
        verify(mapper).toResponse(customer);
    }

    @Test
    void adminDisablingCustomerAlsoDisablesUserAndRevokesRefresh() {
        CustomerRepository customers = mock(CustomerRepository.class);
        UserRepository users = mock(UserRepository.class);
        RefreshTokenService refresh = mock(RefreshTokenService.class);
        CustomerServiceImpl service = new CustomerServiceImpl(customers, mock(CustomerMapper.class),
                mock(OrderRepository.class), users, refresh, mock(CategoryManagerService.class));
        User admin = User.builder().id(9L).username("admin").role(Role.ADMIN).build();
        User alice = User.builder().id(1L).username("alice").role(Role.USER).status("ACTIVE").build();
        Customer customer = Customer.builder().id(1L).user(alice).status("ACTIVE").build();
        when(users.findByUsername("admin")).thenReturn(Optional.of(admin));
        when(customers.findById(1L)).thenReturn(Optional.of(customer));
        when(customers.save(customer)).thenReturn(customer);
        UpdateCustomerRequest request = new UpdateCustomerRequest();
        request.setStatus("INACTIVE");
        service.updateCustomer(1L, request, "admin");
        assertEquals("INACTIVE", customer.getStatus());
        assertEquals("INACTIVE", alice.getStatus());
        verify(refresh).deleteByUsername("alice");
        verify(users).save(alice);
    }

    @Test
    void adminCanAssignProductOwnerWhenActorIsPassed() {
        ProductRepository products = mock(ProductRepository.class);
        UserRepository users = mock(UserRepository.class);
        ProductServiceImpl service = new ProductServiceImpl(products, mock(ProductMapper.class),
                mock(CategoryService.class), mock(OrderItemRepository.class), users, mock(com.example.ecommerce.service.CategoryManagerService.class), mock(com.example.ecommerce.service.ProductAuditService.class));
        Product product = Product.builder().id(1L).name("Product").build();
        User admin = User.builder().id(9L).username("admin").role(Role.ADMIN).build();
        User po = User.builder().id(2L).username("po").role(Role.PRODUCT_OWNER).build();
        when(products.findById(1L)).thenReturn(Optional.of(product));
        when(products.save(product)).thenReturn(product);
        when(users.findByUsername("admin")).thenReturn(Optional.of(admin));
        when(users.findById(2L)).thenReturn(Optional.of(po));
        UpdateProductRequest request = new UpdateProductRequest();
        request.setName("Product");
        request.setOwnerId(2L);
        service.updateProduct(1L, request, "admin");
        assertSame(po, product.getOwner());
        verify(products).save(product);
    }

    @Test
    void refreshEndpointRejectsAccessTokenBeforeRedisLookup() {
        var tokens = mock(com.example.ecommerce.config.JwtTokenProvider.class);
        RefreshTokenService refresh = mock(RefreshTokenService.class);
        TokenBlacklistService blacklist = mock(TokenBlacklistService.class);
        AuthService service = new AuthService(mock(UserRepository.class), mock(CustomerRepository.class),
                mock(org.springframework.security.crypto.password.PasswordEncoder.class),
                mock(org.springframework.security.authentication.AuthenticationManager.class), tokens, blacklist, refresh);
        RefreshTokenRequest request = new RefreshTokenRequest();
        request.setRefreshToken("access-token");
        when(tokens.validateRefreshToken("access-token")).thenReturn(false);
        assertThrows(TokenRefreshException.class, () -> service.refreshToken(request));
        verifyNoInteractions(refresh, blacklist);
    }
}

