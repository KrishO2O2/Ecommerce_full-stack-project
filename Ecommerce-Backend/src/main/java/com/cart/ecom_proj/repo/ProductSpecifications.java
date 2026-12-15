package com.cart.ecom_proj.repo;

import com.cart.ecom_proj.model.Product;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class ProductSpecifications {

    private ProductSpecifications() {
    }

    public static Specification<Product> withFilters(
            String category,
            String keyword,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            Boolean available) {
        List<Specification<Product>> specs = new ArrayList<>();

        if (category != null && !category.isBlank()) {
            String normalizedCategory = category.trim().toLowerCase(Locale.ROOT);
            specs.add((root, query, cb) ->
                    cb.equal(cb.lower(root.get("category")), normalizedCategory));
        }

        if (keyword != null && !keyword.isBlank()) {
            String pattern = "%" + keyword.trim().toLowerCase(Locale.ROOT) + "%";
            specs.add((root, query, cb) -> cb.or(
                    cb.like(cb.lower(root.get("name")), pattern),
                    cb.like(cb.lower(root.get("description")), pattern),
                    cb.like(cb.lower(root.get("brand")), pattern),
                    cb.like(cb.lower(root.get("category")), pattern)
            ));
        }

        if (minPrice != null) {
            specs.add((root, query, cb) ->
                    cb.greaterThanOrEqualTo(root.get("price"), minPrice));
        }

        if (maxPrice != null) {
            specs.add((root, query, cb) ->
                    cb.lessThanOrEqualTo(root.get("price"), maxPrice));
        }

        if (available != null) {
            specs.add((root, query, cb) ->
                    cb.equal(root.get("productAvailable"), available));
        }

        return Specification.allOf(specs);
    }
}
