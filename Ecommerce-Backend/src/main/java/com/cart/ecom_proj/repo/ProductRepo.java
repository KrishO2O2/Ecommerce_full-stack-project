package com.cart.ecom_proj.repo;

import com.cart.ecom_proj.model.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;

@Repository
public interface ProductRepo extends JpaRepository<Product, Long>, JpaSpecificationExecutor<Product> {

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE Product p
            SET p.stockQuantity = p.stockQuantity - :qty,
                p.productAvailable = CASE WHEN (p.stockQuantity - :qty) > 0 THEN true ELSE false END,
                p.updatedAt = :now
            WHERE p.id = :productId
              AND p.productAvailable = true
              AND p.stockQuantity >= :qty
            """)
    int decrementStock(
            @Param("productId") Long productId,
            @Param("qty") int qty,
            @Param("now") Instant now);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE Product p
            SET p.stockQuantity = p.stockQuantity + :qty,
                p.productAvailable = true,
                p.updatedAt = :now
            WHERE p.id = :productId
            """)
    int restoreStock(
            @Param("productId") Long productId,
            @Param("qty") int qty,
            @Param("now") Instant now);
}
