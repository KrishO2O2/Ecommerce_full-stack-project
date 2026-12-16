package com.cart.ecom_proj.service;

import com.cart.ecom_proj.dto.PageResponse;
import com.cart.ecom_proj.dto.ProductRequest;
import com.cart.ecom_proj.dto.ProductResponse;
import com.cart.ecom_proj.exception.InvalidFileException;
import com.cart.ecom_proj.exception.ResourceNotFoundException;
import com.cart.ecom_proj.exception.StorageFileNotFoundException;
import com.cart.ecom_proj.model.Product;
import com.cart.ecom_proj.repo.ProductRepo;
import com.cart.ecom_proj.repo.ProductSpecifications;
import com.cart.ecom_proj.storage.StorageService;
import com.cart.ecom_proj.storage.StoredObject;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.math.BigDecimal;
import java.util.Set;

@Service
public class ProductService {

    private static final int MAX_PAGE_SIZE = 50;
    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "id", "name", "price", "releaseDate", "createdAt"
    );

    private final ProductRepo repo;
    private final StorageService storageService;

    public ProductService(ProductRepo repo, StorageService storageService) {
        this.repo = repo;
        this.storageService = storageService;
    }

    public record ProductImageResource(Resource resource, String contentType, String filename) {
    }

    @Transactional(readOnly = true)
    public PageResponse<ProductResponse> getProducts(
            String category,
            String keyword,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            Boolean available,
            int page,
            int size,
            String sortBy,
            String sortDir) {
        if (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0) {
            throw new IllegalArgumentException("minPrice cannot exceed maxPrice");
        }
        String validatedSortField = validateSortField(sortBy);
        Sort.Direction direction = "desc".equalsIgnoreCase(sortDir) ? Sort.Direction.DESC : Sort.Direction.ASC;
        int clampedPage = Math.max(0, page);
        int clampedSize = Math.min(Math.max(1, size), MAX_PAGE_SIZE);
        Pageable pageable = PageRequest.of(clampedPage, clampedSize, Sort.by(direction, validatedSortField));

        Page<ProductResponse> result = repo
                .findAll(ProductSpecifications.withFilters(category, keyword, minPrice, maxPrice, available), pageable)
                .map(this::toResponse);
        return PageResponse.from(result);
    }

    @Transactional(readOnly = true)
    public ProductResponse getProductById(Long id) {
        return toResponse(findProductOrThrow(id));
    }

    @Transactional(readOnly = true)
    public ProductImageResource getProductImage(Long id) {
        Product product = findProductOrThrow(id);
        if (product.getImageKey() == null || product.getImageKey().isBlank()) {
            throw new StorageFileNotFoundException("Product " + id + " does not have an image");
        }
        Resource resource = storageService.load(product.getImageKey());
        String contentType = product.getImageType() != null && !product.getImageType().isBlank()
                ? product.getImageType()
                : "application/octet-stream";
        return new ProductImageResource(resource, contentType, product.getImageName());
    }

    @Transactional
    public ProductResponse createProduct(ProductRequest request, MultipartFile imageFile) {
        if (imageFile == null || imageFile.isEmpty()) {
            throw new InvalidFileException("Product image file is required");
        }
        StoredObject stored = storageService.store(imageFile, "products");
        try {
            Product product = new Product();
            applyRequest(product, request);
            product.setImageKey(stored.key());
            product.setImageName(stored.originalFilename());
            product.setImageType(stored.contentType());
            return toResponse(repo.save(product));
        } catch (RuntimeException ex) {
            storageService.delete(stored.key());
            throw ex;
        }
    }

    @Transactional
    public ProductResponse updateProduct(Long id, ProductRequest request, MultipartFile imageFile) {
        Product existing = findProductOrThrow(id);
        applyRequest(existing, request);

        String previousImageKey = existing.getImageKey();
        StoredObject newlyStored = null;
        if (imageFile != null && !imageFile.isEmpty()) {
            newlyStored = storageService.store(imageFile, "products");
            existing.setImageKey(newlyStored.key());
            existing.setImageName(newlyStored.originalFilename());
            existing.setImageType(newlyStored.contentType());
        }

        try {
            Product saved = repo.save(existing);
            if (newlyStored != null) {
                deleteNonSeedImage(previousImageKey);
            }
            return toResponse(saved);
        } catch (RuntimeException ex) {
            if (newlyStored != null) {
                storageService.delete(newlyStored.key());
            }
            throw ex;
        }
    }

    @Transactional
    public void deleteProduct(Long id) {
        Product existing = findProductOrThrow(id);
        String imageKey = existing.getImageKey();
        repo.delete(existing);
        repo.flush();
        deleteNonSeedImage(imageKey);
    }

    private Product findProductOrThrow(Long id) {
        return repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with id: " + id));
    }

    private void applyRequest(Product product, ProductRequest request) {
        product.setName(request.name().trim());
        product.setDescription(request.description().trim());
        product.setBrand(request.brand().trim());
        product.setPrice(request.price());
        product.setCategory(request.category().trim());
        product.setReleaseDate(request.releaseDate());
        product.setStockQuantity(request.stockQuantity());
        product.setProductAvailable(request.productAvailable() && request.stockQuantity() > 0);
    }

    private String validateSortField(String sortBy) {
        if (sortBy == null || sortBy.isBlank()) {
            return "id";
        }
        String trimmed = sortBy.trim();
        if (!ALLOWED_SORT_FIELDS.contains(trimmed)) {
            throw new IllegalArgumentException(
                    "Invalid sortBy field '" + trimmed + "'. Allowed fields: " + String.join(", ", ALLOWED_SORT_FIELDS));
        }
        return trimmed;
    }

    private void deleteNonSeedImage(String imageKey) {
        if (imageKey != null && !imageKey.isBlank() && !imageKey.startsWith("seed/")) {
            storageService.delete(imageKey);
        }
    }

    public static String resolveImageUrl(Product product) {
        if (product == null || product.getImageKey() == null || product.getImageKey().isBlank()) {
            return null;
        }
        String path = "/api/v1/products/" + product.getId() + "/image";
        return RequestContextHolder.getRequestAttributes() != null
                ? ServletUriComponentsBuilder.fromCurrentContextPath().path(path).toUriString()
                : path;
    }

    private ProductResponse toResponse(Product product) {
        return new ProductResponse(
                product.getId(),
                product.getName(),
                product.getDescription(),
                product.getBrand(),
                product.getPrice(),
                product.getCategory(),
                product.getReleaseDate(),
                product.isProductAvailable(),
                product.getStockQuantity(),
                product.getImageName(),
                resolveImageUrl(product),
                product.getCreatedAt(),
                product.getUpdatedAt()
        );
    }
}
