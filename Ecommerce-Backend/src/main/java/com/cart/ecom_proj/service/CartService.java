package com.cart.ecom_proj.service;

import com.cart.ecom_proj.dto.CartItemRequest;
import com.cart.ecom_proj.dto.CartItemResponse;
import com.cart.ecom_proj.dto.CartResponse;
import com.cart.ecom_proj.dto.MergeCartRequest;
import com.cart.ecom_proj.exception.InsufficientStockException;
import com.cart.ecom_proj.exception.ResourceNotFoundException;
import com.cart.ecom_proj.model.Cart;
import com.cart.ecom_proj.model.CartItem;
import com.cart.ecom_proj.model.Product;
import com.cart.ecom_proj.model.User;
import com.cart.ecom_proj.repo.CartRepo;
import com.cart.ecom_proj.repo.ProductRepo;
import com.cart.ecom_proj.repo.UserRepo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class CartService {

    private final CartRepo cartRepo;
    private final ProductRepo productRepo;
    private final UserRepo userRepo;

    public CartService(CartRepo cartRepo, ProductRepo productRepo, UserRepo userRepo) {
        this.cartRepo = cartRepo;
        this.productRepo = productRepo;
        this.userRepo = userRepo;
    }

    @Transactional(readOnly = true)
    public CartResponse getCart(Long userId) {
        return cartRepo.findByUserId(userId)
                .map(this::toResponse)
                .orElseGet(CartService::emptyCartResponse);
    }

    @Transactional
    public CartResponse addItem(Long userId, CartItemRequest request) {
        Product product = findProductOrThrow(request.productId());
        Cart cart = getOrCreateCart(userId);

        CartItem existing = findCartItem(cart, product.getId());
        int targetQuantity = (existing != null ? existing.getQuantity() : 0) + request.quantity();
        validateProductStock(product, targetQuantity);

        if (existing != null) {
            existing.setQuantity(targetQuantity);
        } else {
            cart.addItem(new CartItem(product, targetQuantity));
        }
        return toResponse(cartRepo.saveAndFlush(cart));
    }

    @Transactional
    public CartResponse updateItemQuantity(Long userId, Long productId, int quantity) {
        Cart cart = cartRepo.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Cart not found for user"));
        CartItem existing = findCartItem(cart, productId);
        if (existing == null) {
            throw new ResourceNotFoundException("Product " + productId + " is not in the cart");
        }
        Product product = findProductOrThrow(productId);
        validateProductStock(product, quantity);

        existing.setQuantity(quantity);
        return toResponse(cartRepo.saveAndFlush(cart));
    }

    @Transactional
    public CartResponse removeItem(Long userId, Long productId) {
        Cart cart = cartRepo.findByUserId(userId).orElse(null);
        if (cart == null) {
            return emptyCartResponse();
        }
        CartItem existing = findCartItem(cart, productId);
        if (existing != null) {
            cart.removeItem(existing);
            return toResponse(cartRepo.saveAndFlush(cart));
        }
        return toResponse(cart);
    }

    @Transactional
    public void clearCart(Long userId) {
        cartRepo.findByUserId(userId).ifPresent(cart -> {
            if (!cart.getItems().isEmpty()) {
                cart.getItems().clear();
                cartRepo.saveAndFlush(cart);
            }
        });
    }

    @Transactional
    public CartResponse mergeGuestCart(Long userId, MergeCartRequest request) {
        if (request.items().isEmpty()) {
            return getCart(userId);
        }

        Map<Long, Integer> guestQuantities = new LinkedHashMap<>();
        for (CartItemRequest item : request.items()) {
            guestQuantities.merge(item.productId(), item.quantity(), Integer::sum);
        }

        Map<Long, Product> productsById = productRepo.findAllById(guestQuantities.keySet()).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));

        Cart cart = getOrCreateCart(userId);
        Map<Long, CartItem> existingByProductId = cart.getItems().stream()
                .collect(Collectors.toMap(item -> item.getProduct().getId(), Function.identity()));

        for (Map.Entry<Long, Integer> entry : guestQuantities.entrySet()) {
            Product product = productsById.get(entry.getKey());
            if (product == null || !product.isProductAvailable() || product.getStockQuantity() <= 0) {
                continue;
            }
            CartItem existing = existingByProductId.get(product.getId());
            int currentQty = existing != null ? existing.getQuantity() : 0;
            int clampedQty = Math.min(currentQty + entry.getValue(), product.getStockQuantity());
            if (clampedQty <= 0) {
                continue;
            }
            if (existing != null) {
                existing.setQuantity(clampedQty);
            } else {
                CartItem created = new CartItem(product, clampedQty);
                cart.addItem(created);
                existingByProductId.put(product.getId(), created);
            }
        }

        return toResponse(cartRepo.saveAndFlush(cart));
    }

    private Cart getOrCreateCart(Long userId) {
        return cartRepo.findByUserId(userId).orElseGet(() -> {
            User user = userRepo.findById(userId)
                    .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));
            return cartRepo.save(new Cart(user));
        });
    }

    private Product findProductOrThrow(Long productId) {
        return productRepo.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with id: " + productId));
    }

    private CartItem findCartItem(Cart cart, Long productId) {
        return cart.getItems().stream()
                .filter(item -> item.getProduct().getId().equals(productId))
                .findFirst()
                .orElse(null);
    }

    private void validateProductStock(Product product, int requestedQty) {
        if (!product.isProductAvailable() || product.getStockQuantity() <= 0) {
            throw new InsufficientStockException("Product '" + product.getName() + "' is currently out of stock");
        }
        if (requestedQty > product.getStockQuantity()) {
            throw new InsufficientStockException(
                    "Only " + product.getStockQuantity() + " unit(s) available for '" + product.getName() + "'");
        }
    }

    private CartResponse toResponse(Cart cart) {
        List<CartItemResponse> itemResponses = cart.getItems().stream()
                .map(item -> {
                    Product p = item.getProduct();
                    BigDecimal lineTotal = p.getPrice().multiply(BigDecimal.valueOf(item.getQuantity()));
                    return new CartItemResponse(
                            p.getId(),
                            p.getName(),
                            p.getBrand(),
                            p.getPrice(),
                            item.getQuantity(),
                            lineTotal,
                            p.getStockQuantity(),
                            p.isProductAvailable(),
                            ProductService.resolveImageUrl(p)
                    );
                })
                .toList();

        int totalItems = itemResponses.stream().mapToInt(CartItemResponse::quantity).sum();
        BigDecimal totalAmount = itemResponses.stream()
                .map(CartItemResponse::lineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return new CartResponse(itemResponses, totalItems, totalAmount);
    }

    private static CartResponse emptyCartResponse() {
        return new CartResponse(List.of(), 0, BigDecimal.ZERO);
    }
}
