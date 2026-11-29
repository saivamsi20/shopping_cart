package com.example.shoppingcart.notifications;

import com.example.shoppingcart.common.persistence.AuditedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "notification_outbox")
public class NotificationOutboxEntity extends AuditedEntity {
  @Column(name = "event_type", nullable = false, length = 80)
  private String eventType;

  @Column(name = "aggregate_type", nullable = false, length = 80)
  private String aggregateType;

  @Column(name = "aggregate_id", nullable = false, columnDefinition = "uuid")
  private UUID aggregateId;

  @Column(name = "payload", nullable = false, columnDefinition = "text")
  private String payload;

  @Enumerated(EnumType.STRING)
  @Column(name = "status", nullable = false, length = 16)
  private NotificationOutboxStatus status;

  @Column(name = "attempt_count", nullable = false)
  private int attemptCount;

  @Column(name = "next_attempt_at", nullable = false)
  private Instant nextAttemptAt;

  @Column(name = "claimed_at")
  private Instant claimedAt;

  @Column(name = "delivered_at")
  private Instant deliveredAt;

  @Column(name = "last_error", length = 500)
  private String lastError;

  protected NotificationOutboxEntity() {}

  public NotificationOutboxEntity(
      String eventType, String aggregateType, UUID aggregateId, String payload) {
    this.eventType = eventType;
    this.aggregateType = aggregateType;
    this.aggregateId = aggregateId;
    this.payload = payload;
    this.status = NotificationOutboxStatus.PENDING;
    this.attemptCount = 0;
    this.nextAttemptAt = Instant.now();
  }

  public String getEventType() {
    return eventType;
  }

  public String getAggregateType() {
    return aggregateType;
  }

  public UUID getAggregateId() {
    return aggregateId;
  }

  public String getPayload() {
    return payload;
  }

  public NotificationOutboxStatus getStatus() {
    return status;
  }

  public int getAttemptCount() {
    return attemptCount;
  }

  public Instant getNextAttemptAt() {
    return nextAttemptAt;
  }

  public Instant getClaimedAt() {
    return claimedAt;
  }

  public Instant getDeliveredAt() {
    return deliveredAt;
  }

  public String getLastError() {
    return lastError;
  }

  public void markProcessing(Instant now) {
    status = NotificationOutboxStatus.PROCESSING;
    attemptCount = Math.incrementExact(attemptCount);
    claimedAt = now;
    lastError = null;
  }

  public void markDelivered(Instant now) {
    status = NotificationOutboxStatus.DELIVERED;
    claimedAt = null;
    deliveredAt = now;
    lastError = null;
  }

  public void markSuppressed() {
    status = NotificationOutboxStatus.SUPPRESSED;
    claimedAt = null;
    lastError = null;
  }

  public void recordFailure(
      Instant now, int maxAttempts, Duration initialDelay, Duration maxDelay, String errorCode) {
    lastError = errorCode.substring(0, Math.min(errorCode.length(), 500));
    claimedAt = null;
    if (attemptCount >= maxAttempts) {
      status = NotificationOutboxStatus.FAILED;
      return;
    }

    long initialMillis = Math.max(1, initialDelay.toMillis());
    long maximumMillis = Math.max(initialMillis, maxDelay.toMillis());
    int exponent = Math.min(Math.max(attemptCount - 1, 0), 30);
    long multiplier = 1L << exponent;
    long retryMillis =
        initialMillis > maximumMillis / multiplier
            ? maximumMillis
            : Math.min(maximumMillis, initialMillis * multiplier);
    status = NotificationOutboxStatus.PENDING;
    nextAttemptAt = now.plusMillis(retryMillis);
  }
}
