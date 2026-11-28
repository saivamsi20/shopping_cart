package com.example.shoppingcart.inventory;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "inventory_reservations")
public class InventoryReservationEntity {
  @Id
  @Column(nullable = false, columnDefinition = "uuid")
  private UUID id;

  @Column(name = "reservation_id", nullable = false, columnDefinition = "uuid")
  private UUID reservationId;

  @Column(name = "product_id", nullable = false, columnDefinition = "uuid")
  private UUID productId;

  @Column(nullable = false)
  private int quantity;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 16)
  private InventoryReservationStatus status;

  @Column(name = "expires_at", nullable = false)
  private Instant expiresAt;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  protected InventoryReservationEntity() {}

  public InventoryReservationEntity(
      UUID reservationId, UUID productId, int quantity, Instant expiresAt) {
    this.id = UUID.randomUUID();
    this.reservationId = reservationId;
    this.productId = productId;
    this.quantity = quantity;
    this.status = InventoryReservationStatus.ACTIVE;
    this.expiresAt = expiresAt;
  }

  @PrePersist
  protected void createTimestamps() {
    Instant now = Instant.now();
    createdAt = now;
    updatedAt = now;
  }

  @PreUpdate
  protected void updateTimestamp() {
    updatedAt = Instant.now();
  }

  public UUID getId() {
    return id;
  }

  public UUID getReservationId() {
    return reservationId;
  }

  public UUID getProductId() {
    return productId;
  }

  public int getQuantity() {
    return quantity;
  }

  public InventoryReservationStatus getStatus() {
    return status;
  }

  public Instant getExpiresAt() {
    return expiresAt;
  }

  public void markReleased() {
    status = InventoryReservationStatus.RELEASED;
  }

  public void markConsumed() {
    status = InventoryReservationStatus.CONSUMED;
  }

  public void markExpired() {
    status = InventoryReservationStatus.EXPIRED;
  }
}
