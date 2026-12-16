package com.cart.ecom_proj.service;

import com.cart.ecom_proj.dto.PageResponse;
import com.cart.ecom_proj.dto.ProductRequest;
import com.cart.ecom_proj.dto.ProductResponse;
import com.cart.ecom_proj.exception.InvalidFileException;
import com.cart.ecom_proj.exception.ResourceNotFoundException;
import com.cart.ecom_proj.model.Product;
import com.cart.ecom_proj.repo.ProductRepo;
import com.cart.ecom_proj.storage.StorageService;
import com.cart.ecom_proj.storage.StoredObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.mock.web.MockMultipartFile;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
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
class ProductServiceTest {

    @Mock
    private ProductRepo repo;

    @Mock
    private StorageService storageService;

    @InjectMocks
    private ProductService productService;

    @Test
    void getProductsClampsPageSizeAndValidatesSortField() {
        Product p = sampleProduct(1L, "seed/laptop.png");
        when(repo.findAll(ArgumentMatchers.<Specification<Product>>any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(p)));

        PageResponse<ProductResponse> response = productService.getProducts(
                "Laptop", null, null, null, true, 0, 500, "price", "desc");

        assertThat(response.content()).hasSize(1);
        assertThat(response.content().getFirst().imageUrl()).isEqualTo("/api/v1/products/1/image");

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(repo).findAll(ArgumentMatchers.<Specification<Product>>any(), pageableCaptor.capture());
        assertThat(pageableCaptor.getValue().getPageSize()).isEqualTo(50);
    }

    @Test
    void getProductsRejectsUnsupportedSortField() {
        assertThatThrownBy(() -> productService.getProducts(
                null, null, null, null, null, 0, 12, "imageKey", "asc"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Invalid sortBy field");
    }

    @Test
    void createProductCleansUpStoredImageIfPersistenceFails() {
        ProductRequest request = sampleRequest();
        MockMultipartFile image = new MockMultipartFile("imageFile", "p.png", "image/png", new byte[]{1, 2, 3});
        when(storageService.store(image, "products"))
                .thenReturn(new StoredObject("products/abc.png", "p.png", "image/png"));
        when(repo.save(any(Product.class))).thenThrow(new RuntimeException("DB down"));

        assertThatThrownBy(() -> productService.createProduct(request, image))
                .isInstanceOf(RuntimeException.class);

        verify(storageService).delete("products/abc.png");
    }

    @Test
    void createProductRequiresNonEmptyImage() {
        ProductRequest request = sampleRequest();
        MockMultipartFile empty = new MockMultipartFile("imageFile", "empty.png", "image/png", new byte[0]);

        assertThatThrownBy(() -> productService.createProduct(request, empty))
                .isInstanceOf(InvalidFileException.class);
    }

    @Test
    void updateProductPreservesSeedImageAndUpdatesFieldsWhenImageOmitted() {
        Product existing = sampleProduct(7L, "seed/laptop.png");
        when(repo.findById(7L)).thenReturn(Optional.of(existing));
        when(repo.save(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));

        ProductResponse updated = productService.updateProduct(7L, sampleRequest(), null);

        assertThat(updated.name()).isEqualTo("MacBook Pro");
        assertThat(updated.imageUrl()).isEqualTo("/api/v1/products/7/image");
        verify(storageService, never()).delete(any());
    }

    @Test
    void updateProductDeletesOldNonSeedImageWhenReplaced() {
        Product existing = sampleProduct(7L, "products/old-uuid.png");
        MockMultipartFile newImage = new MockMultipartFile("imageFile", "new.png", "image/png", new byte[]{1, 2});
        when(repo.findById(7L)).thenReturn(Optional.of(existing));
        when(storageService.store(eq(newImage), eq("products")))
                .thenReturn(new StoredObject("products/new-uuid.png", "new.png", "image/png"));
        when(repo.save(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));

        productService.updateProduct(7L, sampleRequest(), newImage);

        verify(storageService).delete("products/old-uuid.png");
    }

    @Test
    void deleteProductThrowsWhenMissing() {
        when(repo.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.deleteProduct(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    private Product sampleProduct(Long id, String imageKey) {
        return new Product(
                id, "MacBook Air", "Desc", "Apple", new BigDecimal("1299.00"),
                "Laptop", LocalDate.of(2025, 1, 1), true, 10,
                imageKey, "laptop.png", "image/png", Instant.now(), Instant.now());
    }

    private ProductRequest sampleRequest() {
        return new ProductRequest(
                "MacBook Pro", "Pro laptop", "Apple", new BigDecimal("1999.00"),
                "Laptop", LocalDate.of(2025, 2, 1), true, 5);
    }
}
