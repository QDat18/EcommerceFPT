package com.example.ecommerce.service;

import com.example.ecommerce.entity.ShoppingCart;
import com.example.ecommerce.repository.ShoppingCartRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
@RequiredArgsConstructor
public class ShoppingCartService {

    private final ShoppingCartRepository shoppingCartRepository;

    @Transactional
    public void syncCart(String email, String cartDataJson) {
        if (email == null || email.isBlank()) {
            return;
        }
        Optional<ShoppingCart> optionalCart = shoppingCartRepository.findByCustomerEmail(email);
        if (optionalCart.isPresent()) {
            ShoppingCart cart = optionalCart.get();
            cart.setCartDataJson(cartDataJson);
            // Reset reminded status if they update the cart
            cart.setIsReminded(false);
            shoppingCartRepository.save(cart);
        } else {
            ShoppingCart newCart = ShoppingCart.builder()
                    .customerEmail(email)
                    .cartDataJson(cartDataJson)
                    .isReminded(false)
                    .build();
            shoppingCartRepository.save(newCart);
        }
    }

    @Transactional
    public void clearCart(String email) {
        shoppingCartRepository.findByCustomerEmail(email).ifPresent(cart -> {
            cart.setCartDataJson("[]");
            cart.setIsReminded(false);
            shoppingCartRepository.save(cart);
        });
    }
}
