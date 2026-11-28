package com.example.shoppingcart.inventory;

import com.example.shoppingcart.catalog.ProductEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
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

  @MapsId
  @OneToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "product_id", nullable = false)
  private ProductEntity product;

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

  public UUID getProductId() {
    return productId;
  }

  public ProductEntity getProduct() {
    return product;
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
}
