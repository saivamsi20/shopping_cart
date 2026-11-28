package com.example.shoppingcart.cart;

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

@Entity
@Table(name = "carts")
public class CartEntity extends AuditedEntity {
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "user_id", nullable = false)
  private UserEntity user;

  @Enumerated(EnumType.STRING)
  @Column(name = "status", nullable = false, length = 24)
  private CartStatus status;

  protected CartEntity() {}

  public UserEntity getUser() {
    return user;
  }

  public CartStatus getStatus() {
    return status;
  }
}
