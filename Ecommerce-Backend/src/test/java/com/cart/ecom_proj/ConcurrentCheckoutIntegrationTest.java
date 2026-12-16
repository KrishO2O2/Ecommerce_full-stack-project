package com.cart.ecom_proj;

import com.cart.ecom_proj.dto.CartItemRequest;
import com.cart.ecom_proj.dto.CartResponse;
import com.cart.ecom_proj.dto.CheckoutRequest;
import com.cart.ecom_proj.dto.MergeCartRequest;
import com.cart.ecom_proj.dto.OrderResponse;
import com.cart.ecom_proj.exception.ConflictException;
import com.cart.ecom_proj.exception.InsufficientStockException;
import com.cart.ecom_proj.model.OrderStatus;
import com.cart.ecom_proj.model.Product;
import com.cart.ecom_proj.model.Role;
import com.cart.ecom_proj.model.User;
import com.cart.ecom_proj.repo.ProductRepo;
import com.cart.ecom_proj.repo.UserRepo;
import com.cart.ecom_proj.service.CartService;
import com.cart.ecom_proj.service.OrderService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(properties = {
        "app.jwt.secret=test-only-jwt-signing-key-at-least-32-bytes-long-123456"
})
@Testcontainers
class ConcurrentCheckoutIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    @TempDir
    static Path tempUploadDir;

    @DynamicPropertySource
    static void overrideStorageDir(DynamicPropertyRegistry registry) {
        registry.add("app.storage.local-dir", () -> tempUploadDir.toAbsolutePath().toString());
    }

    @Autowired
    private OrderService orderService;

    @Autowired
    private CartService cartService;

    @Autowired
    private ProductRepo productRepo;

    @Autowired
    private UserRepo userRepo;

    @Test
    void concurrentCheckoutsNeverOversellOrDriveStockNegative() throws Exception {
        Product scarceProduct = createProduct("Limited Edition GPU", new BigDecimal("79999.00"), 3);
        int contenders = 10;
        List<User> buyers = new ArrayList<>();
        for (int i = 0; i < contenders; i++) {
            buyers.add(createUser("buyer-" + i + "@test.local", "Buyer " + i));
        }

        ExecutorService pool = Executors.newFixedThreadPool(contenders);
        CountDownLatch ready = new CountDownLatch(contenders);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger succeeded = new AtomicInteger();
        AtomicInteger outOfStock = new AtomicInteger();

        List<Future<Void>> futures = new ArrayList<>();
        for (User buyer : buyers) {
            Callable<Void> task = () -> {
                ready.countDown();
                start.await();
                try {
                    OrderService.CheckoutResult res = orderService.checkout(
                            buyer.getId(),
                            UUID.randomUUID().toString(),
                            new CheckoutRequest(List.of(new CartItemRequest(scarceProduct.getId(), 1)))
                    );
                    if (res.created()) {
                        succeeded.incrementAndGet();
                    }
                } catch (InsufficientStockException expected) {
                    outOfStock.incrementAndGet();
                }
                return null;
            };
            futures.add(pool.submit(task));
        }

        ready.await();
        start.countDown();
        for (Future<Void> future : futures) {
            future.get();
        }
        pool.shutdown();

        Product reloaded = productRepo.findById(scarceProduct.getId()).orElseThrow();
        assertThat(succeeded.get()).isEqualTo(3);
        assertThat(outOfStock.get()).isEqualTo(7);
        assertThat(reloaded.getStockQuantity()).isZero();
        assertThat(reloaded.isProductAvailable()).isFalse();
    }

    @Test
    void idempotentCheckoutCartMergeAndCancelRestoreWorkEndToEnd() {
        Product product = createProduct("Mechanical Keyboard", new BigDecimal("8499.00"), 5);
        User buyer = createUser("idempotent@test.local", "Idempotent Buyer");

        // 1. Merge guest cart clamps 9 requested to 5 in stock.
        CartResponse merged = cartService.mergeGuestCart(
                buyer.getId(),
                new MergeCartRequest(List.of(new CartItemRequest(product.getId(), 9)))
        );
        assertThat(merged.totalItems()).isEqualTo(5);

        // Adjust to 2 units and checkout via server cart idempotently.
        cartService.updateItemQuantity(buyer.getId(), product.getId(), 2);
        String key = UUID.randomUUID().toString();
        OrderService.CheckoutResult first = orderService.checkout(buyer.getId(), key, null);
        OrderService.CheckoutResult replay = orderService.checkout(buyer.getId(), key, null);

        assertThat(first.created()).isTrue();
        assertThat(replay.created()).isFalse();
        assertThat(replay.order().id()).isEqualTo(first.order().id());
        assertThat(productRepo.findById(product.getId()).orElseThrow().getStockQuantity()).isEqualTo(3);
        assertThat(cartService.getCart(buyer.getId()).items()).isEmpty();

        // Explicit payload mismatch with same key throws ConflictException.
        assertThatThrownBy(() -> orderService.checkout(
                buyer.getId(),
                key,
                new CheckoutRequest(List.of(new CartItemRequest(product.getId(), 1)))))
                .isInstanceOf(ConflictException.class);

        // Cancel restores stock cleanly from 3 back to 5.
        OrderResponse cancelled = orderService.cancelUserOrder(buyer.getId(), first.order().id());
        assertThat(cancelled.status()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(productRepo.findById(product.getId()).orElseThrow().getStockQuantity()).isEqualTo(5);
    }

    private Product createProduct(String name, BigDecimal price, int stock) {
        Product p = new Product();
        p.setName(name);
        p.setBrand("ByteBazaar");
        p.setDescription("Integration test item");
        p.setCategory("Electronics");
        p.setPrice(price);
        p.setStockQuantity(stock);
        p.setProductAvailable(stock > 0);
        return productRepo.saveAndFlush(p);
    }

    private User createUser(String email, String fullName) {
        User u = new User();
        u.setEmail(email);
        u.setFullName(fullName);
        u.setPasswordHash("$2a$12$abcdefghijklmnopqrstuu5u1x6k7P7uS8x4l9H2l0mN6a2B3c4D5");
        u.setRole(Role.USER);
        return userRepo.saveAndFlush(u);
    }
}
