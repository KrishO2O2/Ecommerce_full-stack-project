package com.cart.ecom_proj.controller;

import com.cart.ecom_proj.config.SecurityConfig;
import com.cart.ecom_proj.dto.PageResponse;
import com.cart.ecom_proj.dto.ProductRequest;
import com.cart.ecom_proj.dto.ProductResponse;
import com.cart.ecom_proj.exception.GlobalExceptionHandler;
import com.cart.ecom_proj.exception.ResourceNotFoundException;
import com.cart.ecom_proj.exception.UnsupportedMediaTypeException;
import com.cart.ecom_proj.security.LoginRateLimiter;
import com.cart.ecom_proj.service.ProductService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ProductController.class)
@Import({GlobalExceptionHandler.class, SecurityConfig.class})
class ProductControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProductService productService;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @MockitoBean
    private LoginRateLimiter loginRateLimiter;

    @Test
    void getProductsIsPublicAndReturnsPaginatedResponse() throws Exception {
        ProductResponse item = sampleResponse(1L);
        when(productService.getProducts(any(), any(), any(), any(), any(), eq(0), eq(12), eq("id"), eq("asc")))
                .thenReturn(new PageResponse<>(List.of(item), 0, 12, 1, 1, true, true));

        mockMvc.perform(get("/api/v1/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].name").value("MacBook Air"))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void getMissingProductReturnsRfc9457ProblemDetail() throws Exception {
        when(productService.getProductById(404L))
                .thenThrow(new ResourceNotFoundException("Product not found with id: 404"));

        mockMvc.perform(get("/api/v1/products/404"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Resource Not Found"))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.detail").value("Product not found with id: 404"));
    }

    @Test
    void createProductRequiresAuthentication() throws Exception {
        MockMultipartFile validProductJson = new MockMultipartFile(
                "product", "", MediaType.APPLICATION_JSON_VALUE,
                "{\"name\":\"MacBook Air\",\"brand\":\"Apple\",\"description\":\"Fast\",\"price\":1299.00,\"category\":\"Laptop\",\"productAvailable\":true,\"stockQuantity\":5}"
                        .getBytes(StandardCharsets.UTF_8));
        MockMultipartFile image = new MockMultipartFile(
                "imageFile", "a.png", "image/png", new byte[]{1, 2, 3});

        mockMvc.perform(multipart("/api/v1/products")
                        .file(validProductJson)
                        .file(image))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.title").value("Unauthorized"));
    }

    @Test
    void createProductRejectsNonAdminUserWith403() throws Exception {
        MockMultipartFile validProductJson = new MockMultipartFile(
                "product", "", MediaType.APPLICATION_JSON_VALUE,
                "{\"name\":\"MacBook Air\",\"brand\":\"Apple\",\"description\":\"Fast\",\"price\":1299.00,\"category\":\"Laptop\",\"productAvailable\":true,\"stockQuantity\":5}"
                        .getBytes(StandardCharsets.UTF_8));
        MockMultipartFile image = new MockMultipartFile(
                "imageFile", "a.png", "image/png", new byte[]{1, 2, 3});

        mockMvc.perform(multipart("/api/v1/products")
                        .file(validProductJson)
                        .file(image)
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.title").value("Forbidden"));
    }

    @Test
    void createProductReturns400ProblemDetailOnInvalidDto() throws Exception {
        MockMultipartFile invalidProductJson = new MockMultipartFile(
                "product", "", MediaType.APPLICATION_JSON_VALUE,
                "{\"name\":\"\",\"brand\":\"\",\"description\":\"\",\"price\":-5,\"category\":\"\",\"productAvailable\":true,\"stockQuantity\":-1}"
                        .getBytes(StandardCharsets.UTF_8));
        MockMultipartFile image = new MockMultipartFile(
                "imageFile", "a.png", "image/png", new byte[]{1, 2, 3});

        mockMvc.perform(multipart("/api/v1/products")
                        .file(invalidProductJson)
                        .file(image)
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Validation Failed"))
                .andExpect(jsonPath("$.errors.name").exists())
                .andExpect(jsonPath("$.errors.price").exists())
                .andExpect(jsonPath("$.errors.stockQuantity").exists());
    }

    @Test
    void createProductReturns415OnUnsupportedImageMediaType() throws Exception {
        MockMultipartFile validProductJson = new MockMultipartFile(
                "product", "", MediaType.APPLICATION_JSON_VALUE,
                "{\"name\":\"Laptop\",\"brand\":\"Apple\",\"description\":\"Fast\",\"price\":999.00,\"category\":\"Laptop\",\"productAvailable\":true,\"stockQuantity\":5}"
                        .getBytes(StandardCharsets.UTF_8));
        MockMultipartFile svgFile = new MockMultipartFile(
                "imageFile", "evil.svg", "image/svg+xml", "<svg/>".getBytes(StandardCharsets.UTF_8));

        when(productService.createProduct(any(ProductRequest.class), any()))
                .thenThrow(new UnsupportedMediaTypeException("Only PNG, JPEG, and WebP images are supported"));

        mockMvc.perform(multipart("/api/v1/products")
                        .file(validProductJson)
                        .file(svgFile)
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.title").value("Unsupported Media Type"));
    }

    @Test
    void createProductReturns201WithLocationHeaderForAdmin() throws Exception {
        MockMultipartFile validProductJson = new MockMultipartFile(
                "product", "", MediaType.APPLICATION_JSON_VALUE,
                "{\"name\":\"MacBook Air\",\"brand\":\"Apple\",\"description\":\"Fast\",\"price\":1299.00,\"category\":\"Laptop\",\"productAvailable\":true,\"stockQuantity\":5}"
                        .getBytes(StandardCharsets.UTF_8));
        MockMultipartFile image = new MockMultipartFile(
                "imageFile", "a.png", "image/png", new byte[]{1, 2, 3});

        when(productService.createProduct(any(ProductRequest.class), any()))
                .thenReturn(sampleResponse(42L));

        mockMvc.perform(multipart("/api/v1/products")
                        .file(validProductJson)
                        .file(image)
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/v1/products/42"))
                .andExpect(jsonPath("$.id").value(42));
    }

    @Test
    void deleteProductReturns204ForAdmin() throws Exception {
        doNothing().when(productService).deleteProduct(5L);

        mockMvc.perform(delete("/api/v1/products/5")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isNoContent());
    }

    private ProductResponse sampleResponse(Long id) {
        return new ProductResponse(
                id, "MacBook Air", "Fast", "Apple", new BigDecimal("1299.00"),
                "Laptop", LocalDate.of(2025, 1, 1), true, 5,
                "a.png", "http://localhost/api/v1/products/" + id + "/image",
                Instant.now(), Instant.now());
    }
}
