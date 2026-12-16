package com.cart.ecom_proj.service;

import com.cart.ecom_proj.dto.CartItemRequest;
import com.cart.ecom_proj.dto.CheckoutRequest;
import com.cart.ecom_proj.dto.OrderItemResponse;
import com.cart.ecom_proj.dto.OrderResponse;
import com.cart.ecom_proj.dto.PageResponse;
import com.cart.ecom_proj.exception.ConflictException;
import com.cart.ecom_proj.exception.InsufficientStockException;
import com.cart.ecom_proj.exception.ResourceNotFoundException;
import com.cart.ecom_proj.model.Cart;
import com.cart.ecom_proj.model.CartItem;
import com.cart.ecom_proj.model.Order;
import com.cart.ecom_proj.model.OrderItem;
import com.cart.ecom_proj.model.OrderStatus;
import com.cart.ecom_proj.model.Product;
import com.cart.ecom_proj.model.User;
import com.cart.ecom_proj.repo.CartRepo;
import com.cart.ecom_proj.repo.OrderRepo;
import com.cart.ecom_proj.repo.ProductRepo;
import com.cart.ecom_proj.repo.UserRepo;
import com.cart.ecom_proj.security.TokenHashUtil;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionOperations;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class OrderService {

    private static final int MAX_PAGE_SIZE = 50;

    private final OrderRepo orderRepo;
    private final CartRepo cartRepo;
    private final ProductRepo productRepo;
    private final UserRepo userRepo;
    private final TransactionOperations txOps;

    public OrderService(
            OrderRepo orderRepo,
            CartRepo cartRepo,
            ProductRepo productRepo,
            UserRepo userRepo,
            TransactionOperations txOps) {
        this.orderRepo = orderRepo;
        this.cartRepo = cartRepo;
        this.productRepo = productRepo;
        this.userRepo = userRepo;
        this.txOps = txOps;
    }

    public record CheckoutResult(OrderResponse order, boolean created) {
    }

    public CheckoutResult checkout(Long userId, String rawIdempotencyKey, CheckoutRequest request) {
        String idempotencyKey = normalizeIdempotencyKey(rawIdempotencyKey);
        Map<Long, Integer> explicitLines = toSortedLines(request);
        String explicitHash = explicitLines != null ? computeLinesHash(explicitLines) : null;

        CheckoutResult existing = findExistingIdempotentOrder(userId, idempotencyKey, explicitHash);
        if (existing != null) {
            return existing;
        }

        try {
            return txOps.execute(status -> executeCheckoutTx(userId, idempotencyKey, explicitLines, explicitHash));
        } catch (DataIntegrityViolationException ex) {
            CheckoutResult racedWinner = findExistingIdempotentOrder(userId, idempotencyKey, explicitHash);
            if (racedWinner != null) {
                return racedWinner;
            }
            throw ex;
        }
    }

    @Transactional(readOnly = true)
    public PageResponse<OrderResponse> getUserOrders(Long userId, int page, int size) {
        Pageable pageable = buildOrderPageable(page, size);
        Page<Long> idPage = orderRepo.findIdPageByUserId(userId, pageable);
        return hydrateOrderPage(idPage);
    }

    @Transactional(readOnly = true)
    public OrderResponse getUserOrder(Long userId, Long orderId) {
        Order order = orderRepo.findWithDetailsByIdAndUserId(orderId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id: " + orderId));
        return toResponse(order);
    }

    @Transactional
    public OrderResponse cancelUserOrder(Long userId, Long orderId) {
        Order order = orderRepo.findWithDetailsByIdAndUserId(orderId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id: " + orderId));
        if (order.getStatus() != OrderStatus.PENDING) {
            throw new ConflictException("Only PENDING orders can be cancelled by the customer");
        }
        return transitionAndRestoreIfCancelled(order, OrderStatus.CANCELLED);
    }

    @Transactional(readOnly = true)
    public PageResponse<OrderResponse> getAllOrders(OrderStatus status, int page, int size) {
        Pageable pageable = buildOrderPageable(page, size);
        Page<Long> idPage = orderRepo.findIdPageByStatus(status, pageable);
        return hydrateOrderPage(idPage);
    }

    @Transactional
    public OrderResponse updateOrderStatus(Long orderId, OrderStatus nextStatus) {
        Order order = orderRepo.findWithDetailsById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id: " + orderId));
        if (!order.getStatus().canTransitionTo(nextStatus)) {
            throw new ConflictException(
                    "Cannot transition order " + orderId + " from " + order.getStatus() + " to " + nextStatus);
        }
        return transitionAndRestoreIfCancelled(order, nextStatus);
    }

    private CheckoutResult findExistingIdempotentOrder(Long userId, String idempotencyKey, String explicitHash) {
        return txOps.execute(status -> {
            Order existing = orderRepo.findWithDetailsByUserIdAndIdempotencyKey(userId, idempotencyKey)
                    .orElse(null);
            if (existing == null) {
                return null;
            }
            if (explicitHash != null) {
                if (!explicitHash.equals(existing.getRequestHash())) {
                    throw new ConflictException("Idempotency-Key was already used with a different checkout payload");
                }
                return new CheckoutResult(toResponse(existing), false);
            }
            Cart currentCart = cartRepo.findByUserId(userId).orElse(null);
            if (currentCart != null && !currentCart.getItems().isEmpty()) {
                String cartHash = computeLinesHash(toSortedLines(currentCart));
                if (!cartHash.equals(existing.getRequestHash())) {
                    throw new ConflictException("Idempotency-Key was already used with a different checkout payload");
                }
            }
            return new CheckoutResult(toResponse(existing), false);
        });
    }

    private CheckoutResult executeCheckoutTx(
            Long userId,
            String idempotencyKey,
            Map<Long, Integer> explicitLines,
            String explicitHash) {
        Order existing = orderRepo.findWithDetailsByUserIdAndIdempotencyKey(userId, idempotencyKey)
                .orElse(null);
        if (existing != null) {
            if (explicitHash != null && !explicitHash.equals(existing.getRequestHash())) {
                throw new ConflictException("Idempotency-Key was already used with a different checkout payload");
            }
            return new CheckoutResult(toResponse(existing), false);
        }

        Cart cart = cartRepo.findByUserId(userId).orElse(null);
        Map<Long, Integer> linesToOrder;
        String requestHash;
        if (explicitLines != null) {
            linesToOrder = explicitLines;
            requestHash = explicitHash;
        } else {
            if (cart == null || cart.getItems().isEmpty()) {
                throw new IllegalArgumentException("Cannot checkout with an empty cart");
            }
            linesToOrder = toSortedLines(cart);
            requestHash = computeLinesHash(linesToOrder);
        }

        Instant now = Instant.now();
        // Acquire product row locks strictly in ascending productId order to eliminate deadlocks.
        for (Map.Entry<Long, Integer> entry : linesToOrder.entrySet()) {
            Long productId = entry.getKey();
            int qty = entry.getValue();
            int updated = productRepo.decrementStock(productId, qty, now);
            if (updated != 1) {
                Product product = productRepo.findById(productId)
                        .orElseThrow(() -> new ResourceNotFoundException("Product not found with id: " + productId));
                throw new InsufficientStockException(
                        "Insufficient stock for '" + product.getName()
                                + "' (requested " + qty + ", available " + product.getStockQuantity() + ")");
            }
        }

        User user = userRepo.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));
        Map<Long, Product> productsById = productRepo.findAllById(linesToOrder.keySet()).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));

        Order order = new Order();
        order.setUser(user);
        order.setStatus(OrderStatus.PENDING);
        order.setIdempotencyKey(idempotencyKey);
        order.setRequestHash(requestHash);

        BigDecimal totalAmount = BigDecimal.ZERO;
        for (Map.Entry<Long, Integer> entry : linesToOrder.entrySet()) {
            Product product = productsById.get(entry.getKey());
            if (product == null) {
                throw new ResourceNotFoundException("Product not found with id: " + entry.getKey());
            }
            int qty = entry.getValue();
            BigDecimal lineTotal = product.getPrice().multiply(BigDecimal.valueOf(qty));
            OrderItem item = new OrderItem();
            item.setProduct(product);
            item.setProductName(product.getName());
            item.setProductBrand(product.getBrand());
            item.setUnitPrice(product.getPrice());
            item.setQuantity(qty);
            item.setLineTotal(lineTotal);
            order.addItem(item);
            totalAmount = totalAmount.add(lineTotal);
        }
        order.setTotalAmount(totalAmount);

        Order savedOrder = orderRepo.saveAndFlush(order);
        syncCartAfterCheckout(userId, linesToOrder, explicitLines == null);

        Order hydrated = orderRepo.findWithDetailsById(savedOrder.getId()).orElse(savedOrder);
        return new CheckoutResult(toResponse(hydrated), true);
    }

    private void syncCartAfterCheckout(Long userId, Map<Long, Integer> orderedLines, boolean clearAll) {
        cartRepo.findByUserId(userId).ifPresent(cart -> {
            if (cart.getItems().isEmpty()) {
                return;
            }
            if (clearAll) {
                cart.getItems().clear();
            } else {
                cart.getItems().removeIf(item -> {
                    Integer orderedQty = orderedLines.get(item.getProduct().getId());
                    if (orderedQty == null) {
                        return false;
                    }
                    int remaining = item.getQuantity() - orderedQty;
                    if (remaining <= 0) {
                        return true;
                    }
                    item.setQuantity(remaining);
                    return false;
                });
            }
            cartRepo.saveAndFlush(cart);
        });
    }

    private OrderResponse transitionAndRestoreIfCancelled(Order order, OrderStatus nextStatus) {
        if (nextStatus == OrderStatus.CANCELLED) {
            Instant now = Instant.now();
            order.getItems().stream()
                    .sorted(Comparator.comparing(item -> item.getProduct().getId()))
                    .forEach(item -> productRepo.restoreStock(item.getProduct().getId(), item.getQuantity(), now));
        }
        order.setStatus(nextStatus);
        Order saved = orderRepo.saveAndFlush(order);
        Order hydrated = orderRepo.findWithDetailsById(saved.getId()).orElse(saved);
        return toResponse(hydrated);
    }

    private PageResponse<OrderResponse> hydrateOrderPage(Page<Long> idPage) {
        if (idPage.getContent().isEmpty()) {
            return new PageResponse<>(
                    List.of(),
                    idPage.getNumber(),
                    idPage.getSize(),
                    idPage.getTotalElements(),
                    idPage.getTotalPages(),
                    idPage.isFirst(),
                    idPage.isLast()
            );
        }
        Map<Long, Order> ordersById = orderRepo.findAllWithDetailsByIdIn(idPage.getContent()).stream()
                .collect(Collectors.toMap(Order::getId, Function.identity()));
        List<OrderResponse> content = idPage.getContent().stream()
                .map(ordersById::get)
                .filter(java.util.Objects::nonNull)
                .map(this::toResponse)
                .toList();

        return new PageResponse<>(
                content,
                idPage.getNumber(),
                idPage.getSize(),
                idPage.getTotalElements(),
                idPage.getTotalPages(),
                idPage.isFirst(),
                idPage.isLast()
        );
    }

    private Pageable buildOrderPageable(int page, int size) {
        int clampedPage = Math.max(0, page);
        int clampedSize = Math.min(Math.max(1, size), MAX_PAGE_SIZE);
        return PageRequest.of(
                clampedPage,
                clampedSize,
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))
        );
    }

    private String normalizeIdempotencyKey(String rawKey) {
        if (rawKey == null || rawKey.isBlank()) {
            throw new IllegalArgumentException("Idempotency-Key header is required");
        }
        String trimmed = rawKey.trim();
        if (trimmed.length() > 100) {
            throw new IllegalArgumentException("Idempotency-Key header must not exceed 100 characters");
        }
        return trimmed;
    }

    private Map<Long, Integer> toSortedLines(CheckoutRequest request) {
        if (request == null || request.items() == null || request.items().isEmpty()) {
            return null;
        }
        Map<Long, Integer> sorted = new TreeMap<>();
        for (CartItemRequest item : request.items()) {
            sorted.merge(item.productId(), item.quantity(), Integer::sum);
        }
        return sorted;
    }

    private Map<Long, Integer> toSortedLines(Cart cart) {
        Map<Long, Integer> sorted = new TreeMap<>();
        for (CartItem item : cart.getItems()) {
            sorted.merge(item.getProduct().getId(), item.getQuantity(), Integer::sum);
        }
        return sorted;
    }

    private String computeLinesHash(Map<Long, Integer> sortedLines) {
        String canonical = sortedLines.entrySet().stream()
                .map(e -> e.getKey() + "=" + e.getValue())
                .collect(Collectors.joining(";"));
        return TokenHashUtil.sha256Hex("CHECKOUT:" + canonical);
    }

    private OrderResponse toResponse(Order order) {
        List<OrderItemResponse> itemResponses = order.getItems().stream()
                .map(item -> new OrderItemResponse(
                        item.getProduct().getId(),
                        item.getProductName(),
                        item.getProductBrand(),
                        item.getUnitPrice(),
                        item.getQuantity(),
                        item.getLineTotal(),
                        ProductService.resolveImageUrl(item.getProduct())
                ))
                .toList();
        int totalItems = itemResponses.stream().mapToInt(OrderItemResponse::quantity).sum();
        return new OrderResponse(
                order.getId(),
                order.getUser().getId(),
                order.getUser().getEmail(),
                order.getUser().getFullName(),
                order.getStatus(),
                order.getTotalAmount(),
                totalItems,
                order.getIdempotencyKey(),
                itemResponses,
                order.getCreatedAt(),
                order.getUpdatedAt()
        );
    }
}
