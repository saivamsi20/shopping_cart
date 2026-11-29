package com.example.shoppingcart.notifications;

import com.example.shoppingcart.catalog.ProductEntity;
import com.example.shoppingcart.common.persistence.AuditedEntity;
import com.example.shoppingcart.identity.UserEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "back_in_stock_requests")
public class BackInStockRequestEntity extends AuditedEntity {
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "product_id", nullable = false)
  private ProductEntity product;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "user_id")
  private UserEntity user;

  @Column(name = "email", nullable = false, length = 320)
  private String email;

  @Enumerated(EnumType.STRING)
  @Column(name = "status", nullable = false, length = 24)
  private BackInStockStatus status;

  @Column(name = "notified_at")
  private Instant notifiedAt;

  protected BackInStockRequestEntity() {}

  public BackInStockRequestEntity(ProductEntity product, UserEntity user, String email) {
    this.product = product;
    this.user = user;
    this.email = email;
    this.status = BackInStockStatus.ACTIVE;
  }

  public void markNotified(Instant at) {
    if (status == BackInStockStatus.ACTIVE) {
      status = BackInStockStatus.NOTIFIED;
      notifiedAt = at;
    }
  }

  public void cancel() {
    status = BackInStockStatus.CANCELLED;
  }

  public ProductEntity getProduct() {
    return product;
  }

  public UserEntity getUser() {
    return user;
  }

  public String getEmail() {
    return email;
  }

  public BackInStockStatus getStatus() {
    return status;
  }

  public Instant getNotifiedAt() {
    return notifiedAt;
  }
}
