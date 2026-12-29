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
import java.util.UUID;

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

  @Column(name = "cart_id", columnDefinition = "uuid")
  private UUID cartId;

  @Column(name = "inventory_reservation_id", columnDefinition = "uuid")
  private UUID inventoryReservationId;

  @Column(name = "checkout_fingerprint", length = 64)
  private String checkoutFingerprint;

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

  public OrderEntity(
      UserEntity user,
      UUID cartId,
      UUID inventoryReservationId,
      String idempotencyKey,
      String checkoutFingerprint,
      String currency,
      BigDecimal subtotal,
      BigDecimal shippingAmount,
      BigDecimal totalAmount,
      String shippingRecipient,
      String shippingAddressLine1,
      String shippingAddressLine2,
      String shippingCity,
      String shippingRegion,
      String shippingPostalCode,
      String shippingCountryCode) {
    this.user = user;
    this.cartId = cartId;
    this.inventoryReservationId = inventoryReservationId;
    this.idempotencyKey = idempotencyKey;
    this.checkoutFingerprint = checkoutFingerprint;
    this.status = OrderStatus.PENDING_PAYMENT;
    this.currency = currency;
    this.subtotal = subtotal;
    this.shippingAmount = shippingAmount;
    this.totalAmount = totalAmount;
    this.shippingRecipient = shippingRecipient;
    this.shippingAddressLine1 = shippingAddressLine1;
    this.shippingAddressLine2 = shippingAddressLine2;
    this.shippingCity = shippingCity;
    this.shippingRegion = shippingRegion;
    this.shippingPostalCode = shippingPostalCode;
    this.shippingCountryCode = shippingCountryCode;
  }

  public void markConfirmed() {
    requirePendingPayment();
    status = OrderStatus.CONFIRMED;
  }

  public void markPaymentFailed() {
    requirePendingPayment();
    status = OrderStatus.PAYMENT_FAILED;
  }

  public void markPaymentReviewRequired() {
    if (status != OrderStatus.PENDING_PAYMENT && status != OrderStatus.PAYMENT_FAILED) {
      throw new IllegalStateException("Only an unpaid order can require payment review.");
    }
    status = OrderStatus.PAYMENT_REVIEW;
  }

  public OrderStatus advanceTo(OrderStatus nextStatus) {
    boolean allowed =
        switch (status) {
          case CONFIRMED -> nextStatus == OrderStatus.PROCESSING;
          case PROCESSING -> nextStatus == OrderStatus.SHIPPED;
          case SHIPPED -> nextStatus == OrderStatus.DELIVERED;
          default -> false;
        };
    if (!allowed) {
      throw new InvalidOrderTransitionException(status, nextStatus);
    }
    OrderStatus previousStatus = status;
    status = nextStatus;
    return previousStatus;
  }

  private void requirePendingPayment() {
    if (status != OrderStatus.PENDING_PAYMENT) {
      throw new IllegalStateException("Only a pending payment order can be completed.");
    }
  }

  public UserEntity getUser() {
    return user;
  }

  public OrderStatus getStatus() {
    return status;
  }

  public String getIdempotencyKey() {
    return idempotencyKey;
  }

  public UUID getCartId() {
    return cartId;
  }

  public UUID getInventoryReservationId() {
    return inventoryReservationId;
  }

  public String getCheckoutFingerprint() {
    return checkoutFingerprint;
  }

  public String getCurrency() {
    return currency;
  }

  public BigDecimal getSubtotal() {
    return subtotal;
  }

  public BigDecimal getShippingAmount() {
    return shippingAmount;
  }

  public BigDecimal getTotalAmount() {
    return totalAmount;
  }

  public String getShippingRecipient() {
    return shippingRecipient;
  }

  public String getShippingAddressLine1() {
    return shippingAddressLine1;
  }

  public String getShippingAddressLine2() {
    return shippingAddressLine2;
  }

  public String getShippingCity() {
    return shippingCity;
  }

  public String getShippingRegion() {
    return shippingRegion;
  }

  public String getShippingPostalCode() {
    return shippingPostalCode;
  }

  public String getShippingCountryCode() {
    return shippingCountryCode;
  }
}
