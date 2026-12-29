package com.example.shoppingcart.inventory;

import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InventoryRepository extends JpaRepository<InventoryEntity, UUID> {
  Optional<InventoryEntity> findByProductId(UUID productId);

  List<InventoryEntity> findAllByProductIdIn(Collection<UUID> productIds);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query(
      "select inventory from InventoryEntity inventory "
          + "where inventory.productId in :productIds order by inventory.productId")
  List<InventoryEntity> lockAllByProductIds(@Param("productIds") Collection<UUID> productIds);
}
