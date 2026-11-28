package com.example.shoppingcart.cart;

import com.example.shoppingcart.catalog.ProductEntity;
import com.example.shoppingcart.common.persistence.AuditedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "cart_items")
public class CartItemEntity extends AuditedEntity {
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "cart_id", nullable = false)
  private CartEntity cart;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "product_id", nullable = false)
  private ProductEntity product;

  @Column(name = "quantity", nullable = false)
  private int quantity;

  protected CartItemEntity() {}

  public CartEntity getCart() {
    return cart;
  }

  public ProductEntity getProduct() {
    return product;
  }

  public int getQuantity() {
    return quantity;
  }
}
