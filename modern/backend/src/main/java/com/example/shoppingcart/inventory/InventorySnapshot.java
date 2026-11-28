package com.example.shoppingcart.inventory;

import java.time.Instant;

public record InventorySnapshot(
    int quantityOnHand, int quantityReserved, int availableQuantity, Instant updatedAt) {
  public static InventorySnapshot from(InventoryEntity inventory) {
    return new InventorySnapshot(
        inventory.getQuantityOnHand(),
        inventory.getQuantityReserved(),
        inventory.getAvailableQuantity(),
        inventory.getUpdatedAt());
  }
}
