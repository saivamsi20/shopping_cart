package com.example.shoppingcart.inventory;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InventoryService {
  private final InventoryRepository inventoryRepository;
  private final ApplicationEventPublisher eventPublisher;

  public InventoryService(
      InventoryRepository inventoryRepository, ApplicationEventPublisher eventPublisher) {
    this.inventoryRepository = inventoryRepository;
    this.eventPublisher = eventPublisher;
  }

  @Transactional
  public void initializeProduct(UUID productId) {
    inventoryRepository.saveAndFlush(new InventoryEntity(productId));
  }

  @Transactional(readOnly = true)
  public InventorySnapshot getInventory(UUID productId) {
    return inventoryRepository
        .findByProductId(productId)
        .map(InventorySnapshot::from)
        .orElseThrow(InventoryNotFoundException::new);
  }

  @Transactional(readOnly = true)
  public Map<UUID, InventorySnapshot> getInventories(Collection<UUID> productIds) {
    if (productIds.isEmpty()) {
      return Map.of();
    }
    return inventoryRepository.findAllByProductIdIn(Set.copyOf(productIds)).stream()
        .collect(
            Collectors.toUnmodifiableMap(InventoryEntity::getProductId, InventorySnapshot::from));
  }

  @Transactional
  public int availableQuantityForUpdate(UUID productId) {
    return lockInventory(productId).getAvailableQuantity();
  }

  @Transactional
  public InventorySnapshot setQuantityOnHand(UUID productId, int quantityOnHand) {
    if (quantityOnHand < 0) {
      throw new InvalidInventoryRequestException("On-hand quantity must be zero or greater.");
    }
    InventoryEntity inventory = lockInventory(productId);
    int availableBefore = inventory.getAvailableQuantity();
    inventory.setQuantityOnHand(quantityOnHand);
    publishIfStockBecameAvailable(productId, availableBefore, inventory.getAvailableQuantity());
    inventoryRepository.flush();
    return InventorySnapshot.from(inventory);
  }

  @Transactional(readOnly = true)
  public Map<UUID, Boolean> inStockFor(Collection<UUID> productIds) {
    if (productIds.isEmpty()) {
      return Map.of();
    }
    Set<UUID> uniqueProductIds = Set.copyOf(productIds);
    Map<UUID, InventoryEntity> inventories =
        inventoryRepository.findAllByProductIdIn(uniqueProductIds).stream()
            .collect(Collectors.toMap(InventoryEntity::getProductId, Function.identity()));
    return uniqueProductIds.stream()
        .collect(
            Collectors.toUnmodifiableMap(
                Function.identity(),
                id -> {
                  InventoryEntity inventory = inventories.get(id);
                  return inventory != null && inventory.getAvailableQuantity() > 0;
                }));
  }

  InventoryEntity lockInventory(UUID productId) {
    return inventoryRepository.lockAllByProductIds(List.of(productId)).stream()
        .findFirst()
        .orElseThrow(InventoryNotFoundException::new);
  }

  private void publishIfStockBecameAvailable(UUID productId, int before, int after) {
    if (before == 0 && after > 0) {
      eventPublisher.publishEvent(new InventoryStockAvailableEvent(productId));
    }
  }
}
