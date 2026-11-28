package com.example.shoppingcart.catalog;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface ProductRepository
    extends JpaRepository<ProductEntity, UUID>, JpaSpecificationExecutor<ProductEntity> {
  Optional<ProductEntity> findBySlugAndStatus(String slug, ProductStatus status);

  boolean existsBySku(String sku);

  boolean existsBySlug(String slug);

  boolean existsBySkuAndIdNot(String sku, UUID id);

  boolean existsBySlugAndIdNot(String slug, UUID id);
}
