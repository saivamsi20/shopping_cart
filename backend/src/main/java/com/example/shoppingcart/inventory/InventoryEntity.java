package com.example.shoppingcart.inventory;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "inventory")
public class InventoryEntity {
  @Id
  @Column(name = "product_id", nullable = false, columnDefinition = "uuid")
  private UUID productId;

  @Column(name = "quantity_on_hand", nullable = false)
  private int quantityOnHand;

  @Column(name = "quantity_reserved", nullable = false)
  private int quantityReserved;

  @Version
  @Column(name = "version", nullable = false)
  private long version;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  @PrePersist
  @PreUpdate
  protected void updateTimestamp() {
    updatedAt = Instant.now();
  }

  protected InventoryEntity() {}

  public InventoryEntity(UUID productId) {
    this.productId = productId;
    this.quantityOnHand = 0;
    this.quantityReserved = 0;
  }

  public UUID getProductId() {
    return productId;
  }

  public int getQuantityOnHand() {
    return quantityOnHand;
  }

  public int getQuantityReserved() {
    return quantityReserved;
  }

  public long getVersion() {
    return version;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }

  public int getAvailableQuantity() {
    return quantityOnHand - quantityReserved;
  }

  public void setQuantityOnHand(int quantity) {
    if (quantity < quantityReserved) {
      throw new InventoryConflictException(
          "On-hand quantity cannot be lower than the quantity already reserved.");
    }
    quantityOnHand = quantity;
  }

  public void reserve(int quantity) {
    if (quantity <= 0 || quantity > getAvailableQuantity()) {
      throw new InsufficientStockException();
    }
    quantityReserved = Math.addExact(quantityReserved, quantity);
  }

  public void releaseReservation(int quantity) {
    if (quantity <= 0 || quantity > quantityReserved) {
      throw new IllegalStateException("Reserved inventory is inconsistent.");
    }
    quantityReserved -= quantity;
  }

  public void consumeReservation(int quantity) {
    if (quantity <= 0 || quantity > quantityReserved || quantity > quantityOnHand) {
      throw new IllegalStateException("Reserved inventory is inconsistent.");
    }
    quantityReserved -= quantity;
    quantityOnHand -= quantity;
  }
}
