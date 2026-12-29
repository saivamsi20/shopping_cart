package com.example.shoppingcart.catalog;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductImageRepository extends JpaRepository<ProductImageEntity, UUID> {
  List<ProductImageEntity> findAllByProduct_IdInOrderByDisplayOrderAsc(Collection<UUID> productIds);

  List<ProductImageEntity> findAllByProduct_IdOrderByDisplayOrderAsc(UUID productId);

  Optional<ProductImageEntity> findByIdAndProduct_Id(UUID id, UUID productId);

  Optional<ProductImageEntity> findByIdAndProduct_Status(UUID id, ProductStatus status);
}
