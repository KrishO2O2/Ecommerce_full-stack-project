package com.cart.ecom_proj.service;

import com.cart.ecom_proj.dto.CartItemRequest;
import com.cart.ecom_proj.dto.CheckoutRequest;
import com.cart.ecom_proj.dto.OrderResponse;
import com.cart.ecom_proj.exception.ConflictException;
import com.cart.ecom_proj.model.Order;
import com.cart.ecom_proj.model.OrderItem;
import com.cart.ecom_proj.model.OrderStatus;
import com.cart.ecom_proj.model.Product;
import com.cart.ecom_proj.model.Role;
import com.cart.ecom_proj.model.User;
import com.cart.ecom_proj.repo.CartRepo;
import com.cart.ecom_proj.repo.OrderRepo;
import com.cart.ecom_proj.repo.ProductRepo;
import com.cart.ecom_proj.repo.UserRepo;
import com.cart.ecom_proj.security.TokenHashUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionOperations;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private OrderRepo orderRepo;
    @Mock
    private CartRepo cartRepo;
    @Mock
    private ProductRepo productRepo;
    @Mock
    private UserRepo userRepo;

    private OrderService orderService;

    @BeforeEach
    void setUp() {
        orderService = new OrderService(
                orderRepo,
                cartRepo,
                productRepo,
                userRepo,
                TransactionOperations.withoutTransaction());
    }

    @Test
    void checkoutReturnsExistingOrderWhenIdempotencyKeyAndPayloadMatch() {
        Order existing = buildOrder(50L, 1L, OrderStatus.PENDING, TokenHashUtil.sha256Hex("CHECKOUT:10=2"));
        when(orderRepo.findWithDetailsByUserIdAndIdempotencyKey(1L, "idem-123"))
                .thenReturn(Optional.of(existing));

        OrderService.CheckoutResult result = orderService.checkout(
                1L,
                "idem-123",
                new CheckoutRequest(List.of(new CartItemRequest(10L, 2))));

        assertThat(result.created()).isFalse();
        assertThat(result.order().id()).isEqualTo(50L);
        verify(productRepo, never()).decrementStock(any(), any(Integer.class), any());
    }

    @Test
    void checkoutThrowsConflictWhenIdempotencyKeyReusedWithDifferentPayload() {
        Order existing = buildOrder(50L, 1L, OrderStatus.PENDING, TokenHashUtil.sha256Hex("CHECKOUT:10=2"));
        when(orderRepo.findWithDetailsByUserIdAndIdempotencyKey(1L, "idem-123"))
                .thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> orderService.checkout(
                1L,
                "idem-123",
                new CheckoutRequest(List.of(new CartItemRequest(10L, 3)))))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("different checkout payload");
    }

    @Test
    void updateOrderStatusRestoresStockOnCancellationAndRejectsInvalidTransitions() {
        Order paid = buildOrder(70L, 1L, OrderStatus.PAID, "hash");
        when(orderRepo.findWithDetailsById(70L)).thenReturn(Optional.of(paid));
        when(orderRepo.saveAndFlush(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        OrderResponse cancelled = orderService.updateOrderStatus(70L, OrderStatus.CANCELLED);

        assertThat(cancelled.status()).isEqualTo(OrderStatus.CANCELLED);
        verify(productRepo).restoreStock(eq(10L), eq(2), any());

        assertThatThrownBy(() -> orderService.updateOrderStatus(70L, OrderStatus.SHIPPED))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("Cannot transition order");
    }

    private static Order buildOrder(Long orderId, Long userId, OrderStatus status, String requestHash) {
        User user = new User();
        user.setId(userId);
        user.setEmail("buyer@example.com");
        user.setFullName("Buyer");
        user.setRole(Role.USER);

        Product product = new Product();
        product.setId(10L);
        product.setName("Laptop");
        product.setBrand("Apple");
        product.setPrice(new BigDecimal("1000.00"));

        Order order = new Order();
        order.setId(orderId);
        order.setUser(user);
        order.setStatus(status);
        order.setTotalAmount(new BigDecimal("2000.00"));
        order.setIdempotencyKey("idem-123");
        order.setRequestHash(requestHash);

        OrderItem item = new OrderItem();
        item.setProduct(product);
        item.setProductName(product.getName());
        item.setProductBrand(product.getBrand());
        item.setUnitPrice(product.getPrice());
        item.setQuantity(2);
        item.setLineTotal(new BigDecimal("2000.00"));
        order.addItem(item);
        return order;
    }
}
