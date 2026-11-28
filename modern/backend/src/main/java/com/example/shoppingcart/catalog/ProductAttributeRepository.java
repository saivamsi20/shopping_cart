package com.example.shoppingcart.catalog;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;

public interface ProductAttributeRepository extends JpaRepository<ProductAttributeEntity, UUID> {
  List<ProductAttributeEntity> findAllByProduct_IdOrderByAttributeNameAsc(UUID productId);

  List<ProductAttributeEntity> findAllByProduct_IdInOrderByAttributeNameAsc(
      Collection<UUID> productIds);

  @Transactional
  void deleteAllByProduct_Id(UUID productId);
}
