package com.example.shoppingcart.cart;

import com.example.shoppingcart.common.persistence.AuditedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "cart_items")
public class CartItemEntity extends AuditedEntity {
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "cart_id", nullable = false)
  private CartEntity cart;

  @Column(name = "product_id", nullable = false, columnDefinition = "uuid")
  private UUID productId;

  @Column(name = "quantity", nullable = false)
  private int quantity;

  protected CartItemEntity() {}

  public CartItemEntity(CartEntity cart, UUID productId, int quantity) {
    this.cart = cart;
    this.productId = productId;
    this.quantity = quantity;
  }

  public CartEntity getCart() {
    return cart;
  }

  public UUID getProductId() {
    return productId;
  }

  public int getQuantity() {
    return quantity;
  }

  public void setQuantity(int quantity) {
    this.quantity = quantity;
  }
}
