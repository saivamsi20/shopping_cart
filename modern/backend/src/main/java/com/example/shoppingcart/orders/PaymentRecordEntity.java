package com.example.shoppingcart.orders;

import com.example.shoppingcart.common.persistence.AuditedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "payment_records")
public class PaymentRecordEntity extends AuditedEntity {
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "order_id", nullable = false)
  private OrderEntity order;

  @Column(name = "provider", nullable = false, length = 80)
  private String provider;

  @Column(name = "provider_reference", length = 200)
  private String providerReference;

  @Column(name = "provider_payment_id", length = 200)
  private String providerPaymentId;

  @Column(name = "checkout_url", length = 2048)
  private String checkoutUrl;

  @Column(name = "expires_at")
  private Instant expiresAt;

  @Enumerated(EnumType.STRING)
  @Column(name = "status", nullable = false, length = 24)
  private PaymentStatus status;

  @Column(name = "idempotency_key", nullable = false, length = 120)
  private String idempotencyKey;

  @Column(name = "amount", nullable = false, precision = 12, scale = 2)
  private BigDecimal amount;

  @Column(name = "currency", nullable = false, length = 3)
  private String currency;

  protected PaymentRecordEntity() {}

  public PaymentRecordEntity(
      OrderEntity order,
      String provider,
      String idempotencyKey,
      BigDecimal amount,
      String currency,
      Instant expiresAt) {
    this.order = order;
    this.provider = provider;
    this.status = PaymentStatus.PENDING;
    this.idempotencyKey = idempotencyKey;
    this.amount = amount;
    this.currency = currency;
    this.expiresAt = expiresAt;
  }

  public void attachCheckout(String providerReference, String checkoutUrl, Instant expiresAt) {
    requirePending();
    if (providerReference == null
        || providerReference.isBlank()
        || checkoutUrl == null
        || expiresAt == null) {
      throw new IllegalArgumentException("A payment link requires its provider ID and URL.");
    }
    this.providerReference = providerReference;
    this.checkoutUrl = checkoutUrl;
    this.expiresAt = expiresAt;
  }

  public void markCaptured(String providerReference, String providerPaymentId) {
    requirePending();
    status = PaymentStatus.CAPTURED;
    if (providerReference != null) this.providerReference = providerReference;
    this.providerPaymentId = providerPaymentId;
  }

  public void markFailed(String providerReference) {
    requirePending();
    status = PaymentStatus.FAILED;
    if (providerReference != null) {
      this.providerReference = providerReference;
    }
  }

  public void markRefundRequired(String providerReference, String providerPaymentId) {
    if (status != PaymentStatus.PENDING && status != PaymentStatus.FAILED) {
      throw new IllegalStateException("Only unresolved payments can require refund review.");
    }
    status = PaymentStatus.REFUND_REQUIRED;
    if (providerReference != null) this.providerReference = providerReference;
    this.providerPaymentId = providerPaymentId;
  }

  private void requirePending() {
    if (status != PaymentStatus.PENDING) {
      throw new IllegalStateException("Only a pending payment can receive an outcome.");
    }
  }

  public OrderEntity getOrder() {
    return order;
  }

  public String getProvider() {
    return provider;
  }

  public String getProviderReference() {
    return providerReference;
  }

  public String getProviderPaymentId() {
    return providerPaymentId;
  }

  public String getCheckoutUrl() {
    return checkoutUrl;
  }

  public Instant getExpiresAt() {
    return expiresAt;
  }

  public PaymentStatus getStatus() {
    return status;
  }

  public String getIdempotencyKey() {
    return idempotencyKey;
  }

  public BigDecimal getAmount() {
    return amount;
  }

  public String getCurrency() {
    return currency;
  }
}
