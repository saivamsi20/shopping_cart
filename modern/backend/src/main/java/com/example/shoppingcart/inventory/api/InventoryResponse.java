package com.example.shoppingcart.inventory.api;

import com.example.shoppingcart.inventory.InventorySnapshot;
import java.time.Instant;

public record InventoryResponse(
    int quantityOnHand, int quantityReserved, int availableQuantity, Instant updatedAt) {
  public static InventoryResponse from(InventorySnapshot snapshot) {
    return new InventoryResponse(
        snapshot.quantityOnHand(),
        snapshot.quantityReserved(),
        snapshot.availableQuantity(),
        snapshot.updatedAt());
  }
}
