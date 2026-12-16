package com.cart.ecom_proj.service;

import com.cart.ecom_proj.dto.CartItemRequest;
import com.cart.ecom_proj.dto.CartResponse;
import com.cart.ecom_proj.dto.MergeCartRequest;
import com.cart.ecom_proj.exception.InsufficientStockException;
import com.cart.ecom_proj.model.Cart;
import com.cart.ecom_proj.model.CartItem;
import com.cart.ecom_proj.model.Product;
import com.cart.ecom_proj.model.Role;
import com.cart.ecom_proj.model.User;
import com.cart.ecom_proj.repo.CartRepo;
import com.cart.ecom_proj.repo.ProductRepo;
import com.cart.ecom_proj.repo.UserRepo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CartServiceTest {

    @Mock
    private CartRepo cartRepo;
    @Mock
    private ProductRepo productRepo;
    @Mock
    private UserRepo userRepo;

    @InjectMocks
    private CartService cartService;

    @Test
    void addItemRejectsWhenQuantityExceedsAvailableStock() {
        User user = buildUser(1L);
        Product laptop = buildProduct(10L, "Laptop", "1000.00", 2, true);
        Cart existingCart = new Cart(user);
        existingCart.addItem(new CartItem(laptop, 2));

        when(productRepo.findById(10L)).thenReturn(Optional.of(laptop));
        when(cartRepo.findByUserId(1L)).thenReturn(Optional.of(existingCart));

        assertThatThrownBy(() -> cartService.addItem(1L, new CartItemRequest(10L, 1)))
                .isInstanceOf(InsufficientStockException.class)
                .hasMessageContaining("Only 2 unit(s) available");
    }

    @Test
    void mergeGuestCartClampsToStockAndSkipsUnavailableProducts() {
        User user = buildUser(1L);
        Product available = buildProduct(10L, "Headphones", "2500.00", 4, true);
        Product outOfStock = buildProduct(11L, "Old Mouse", "500.00", 0, false);

        Cart cart = new Cart(user);
        cart.addItem(new CartItem(available, 2));

        when(productRepo.findAllById(any())).thenReturn(List.of(available, outOfStock));
        when(cartRepo.findByUserId(1L)).thenReturn(Optional.of(cart));
        when(cartRepo.saveAndFlush(any(Cart.class))).thenAnswer(inv -> inv.getArgument(0));

        MergeCartRequest merge = new MergeCartRequest(List.of(
                new CartItemRequest(10L, 5),
                new CartItemRequest(11L, 2),
                new CartItemRequest(999L, 1)
        ));

        CartResponse response = cartService.mergeGuestCart(1L, merge);

        assertThat(response.items()).hasSize(1);
        assertThat(response.items().getFirst().productId()).isEqualTo(10L);
        assertThat(response.items().getFirst().quantity()).isEqualTo(4);
        assertThat(response.totalItems()).isEqualTo(4);
        assertThat(response.totalAmount()).isEqualByComparingTo("10000.00");
    }

    private static User buildUser(Long id) {
        User user = new User();
        user.setId(id);
        user.setEmail("buyer@example.com");
        user.setFullName("Buyer");
        user.setRole(Role.USER);
        return user;
    }

    private static Product buildProduct(Long id, String name, String price, int stock, boolean available) {
        Product p = new Product();
        p.setId(id);
        p.setName(name);
        p.setBrand("Brand");
        p.setDescription("Desc");
        p.setCategory("Electronics");
        p.setPrice(new BigDecimal(price));
        p.setStockQuantity(stock);
        p.setProductAvailable(available);
        return p;
    }
}
