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
      String currency) {
    this.order = order;
    this.provider = provider;
    this.status = PaymentStatus.PENDING;
    this.idempotencyKey = idempotencyKey;
    this.amount = amount;
    this.currency = currency;
  }

  public void markCaptured(String providerReference) {
    requirePending();
    status = PaymentStatus.CAPTURED;
    this.providerReference = providerReference;
  }

  public void markFailed(String providerReference) {
    requirePending();
    status = PaymentStatus.FAILED;
    this.providerReference = providerReference;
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
