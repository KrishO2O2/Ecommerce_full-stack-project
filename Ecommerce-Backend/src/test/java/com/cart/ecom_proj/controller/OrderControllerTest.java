package com.cart.ecom_proj.controller;

import com.cart.ecom_proj.config.AuthProperties;
import com.cart.ecom_proj.config.SecurityConfig;
import com.cart.ecom_proj.dto.OrderItemResponse;
import com.cart.ecom_proj.dto.OrderResponse;
import com.cart.ecom_proj.dto.PageResponse;
import com.cart.ecom_proj.exception.GlobalExceptionHandler;
import com.cart.ecom_proj.model.OrderStatus;
import com.cart.ecom_proj.security.LoginRateLimiter;
import com.cart.ecom_proj.service.OrderService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({OrderController.class, AdminOrderController.class})
@Import({GlobalExceptionHandler.class, SecurityConfig.class, LoginRateLimiter.class, OrderControllerTest.PropsConfig.class})
class OrderControllerTest {

    @EnableConfigurationProperties(AuthProperties.class)
    static class PropsConfig {
    }

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private OrderService orderService;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @Test
    void checkoutRequiresIdempotencyKeyHeaderAndReturns201WhenCreated() throws Exception {
        mockMvc.perform(post("/api/v1/orders/checkout")
                        .with(jwt().jwt(j -> j.subject("7").claim("role", "USER"))
                                .authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isBadRequest());

        OrderResponse sample = sampleOrder(101L, OrderStatus.PENDING);
        when(orderService.checkout(eq(7L), eq("key-1"), any()))
                .thenReturn(new OrderService.CheckoutResult(sample, true));

        mockMvc.perform(post("/api/v1/orders/checkout")
                        .header("Idempotency-Key", "key-1")
                        .with(jwt().jwt(j -> j.subject("7").claim("role", "USER"))
                                .authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", org.hamcrest.Matchers.endsWith("/api/v1/orders/101")))
                .andExpect(jsonPath("$.id").value(101))
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void adminOrdersEndpointsRequireAdminRole() throws Exception {
        mockMvc.perform(get("/api/v1/admin/orders")
                        .with(jwt().jwt(j -> j.subject("7").claim("role", "USER"))
                                .authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        OrderResponse updated = sampleOrder(101L, OrderStatus.SHIPPED);
        when(orderService.getAllOrders(null, 0, 12))
                .thenReturn(new PageResponse<>(List.of(updated), 0, 12, 1, 1, true, true));
        when(orderService.updateOrderStatus(101L, OrderStatus.SHIPPED)).thenReturn(updated);

        mockMvc.perform(get("/api/v1/admin/orders")
                        .with(jwt().jwt(j -> j.subject("1").claim("role", "ADMIN"))
                                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(101));

        mockMvc.perform(patch("/api/v1/admin/orders/101/status")
                        .with(jwt().jwt(j -> j.subject("1").claim("role", "ADMIN"))
                                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"SHIPPED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SHIPPED"));
    }

    private static OrderResponse sampleOrder(Long id, OrderStatus status) {
        return new OrderResponse(
                id,
                7L,
                "buyer@example.com",
                "Buyer",
                status,
                new BigDecimal("1999.00"),
                1,
                "key-1",
                List.of(new OrderItemResponse(5L, "Headphones", "Sony", new BigDecimal("1999.00"), 1, new BigDecimal("1999.00"), null)),
                Instant.now(),
                Instant.now()
        );
    }
}
