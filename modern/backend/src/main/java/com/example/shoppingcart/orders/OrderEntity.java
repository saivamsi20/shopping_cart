package com.example.shoppingcart.orders;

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
import java.math.BigDecimal;

@Entity
@Table(name = "orders")
public class OrderEntity extends AuditedEntity {
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "user_id", nullable = false)
  private UserEntity user;

  @Enumerated(EnumType.STRING)
  @Column(name = "status", nullable = false, length = 32)
  private OrderStatus status;

  @Column(name = "idempotency_key", nullable = false, length = 120)
  private String idempotencyKey;

  @Column(name = "currency", nullable = false, length = 3)
  private String currency;

  @Column(name = "subtotal", nullable = false, precision = 12, scale = 2)
  private BigDecimal subtotal;

  @Column(name = "shipping_amount", nullable = false, precision = 12, scale = 2)
  private BigDecimal shippingAmount;

  @Column(name = "total_amount", nullable = false, precision = 12, scale = 2)
  private BigDecimal totalAmount;

  @Column(name = "shipping_recipient", nullable = false, length = 120)
  private String shippingRecipient;

  @Column(name = "shipping_address_line1", nullable = false, length = 200)
  private String shippingAddressLine1;

  @Column(name = "shipping_address_line2", length = 200)
  private String shippingAddressLine2;

  @Column(name = "shipping_city", nullable = false, length = 120)
  private String shippingCity;

  @Column(name = "shipping_region", nullable = false, length = 120)
  private String shippingRegion;

  @Column(name = "shipping_postal_code", nullable = false, length = 32)
  private String shippingPostalCode;

  @Column(name = "shipping_country_code", nullable = false, length = 2)
  private String shippingCountryCode;

  protected OrderEntity() {}

  public UserEntity getUser() {
    return user;
  }

  public OrderStatus getStatus() {
    return status;
  }

  public String getIdempotencyKey() {
    return idempotencyKey;
  }

  public BigDecimal getTotalAmount() {
    return totalAmount;
  }
}
