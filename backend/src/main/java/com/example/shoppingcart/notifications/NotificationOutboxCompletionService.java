package com.example.shoppingcart.notifications;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationOutboxCompletionService {
  private final NotificationOutboxRepository outboxRepository;
  private final BackInStockRequestRepository backInStockRequestRepository;
  private final int maxAttempts;
  private final Duration initialRetryDelay;
  private final Duration maxRetryDelay;

  public NotificationOutboxCompletionService(
      NotificationOutboxRepository outboxRepository,
      BackInStockRequestRepository backInStockRequestRepository,
      @Value("${app.notifications.outbox.max-attempts:8}") int maxAttempts,
      @Value("${app.notifications.outbox.initial-retry-delay:PT30S}") Duration initialRetryDelay,
      @Value("${app.notifications.outbox.max-retry-delay:PT6H}") Duration maxRetryDelay) {
    this.outboxRepository = outboxRepository;
    this.backInStockRequestRepository = backInStockRequestRepository;
    this.maxAttempts = Math.max(1, maxAttempts);
    this.initialRetryDelay =
        initialRetryDelay.isNegative() || initialRetryDelay.isZero()
            ? Duration.ofSeconds(30)
            : initialRetryDelay;
    this.maxRetryDelay =
        maxRetryDelay.compareTo(this.initialRetryDelay) < 0
            ? this.initialRetryDelay
            : maxRetryDelay;
  }

  @Transactional
  public void delivered(UUID outboxId) {
    NotificationOutboxEntity event = lockProcessing(outboxId);
    Instant now = Instant.now();
    if ("BACK_IN_STOCK".equals(event.getEventType())) {
      backInStockRequestRepository
          .lockById(event.getAggregateId())
          .ifPresent(request -> request.markNotified(now));
    }
    event.markDelivered(now);
  }

  @Transactional
  public void suppressed(UUID outboxId) {
    lockProcessing(outboxId).markSuppressed();
  }

  @Transactional
  public void deliveryFailed(UUID outboxId, String safeErrorCode) {
    NotificationOutboxEntity event = lockProcessing(outboxId);
    event.recordFailure(
        Instant.now(), maxAttempts, initialRetryDelay, maxRetryDelay, safeErrorCode);
  }

  private NotificationOutboxEntity lockProcessing(UUID outboxId) {
    NotificationOutboxEntity event =
        outboxRepository
            .lockById(outboxId)
            .orElseThrow(() -> new IllegalStateException("Notification outbox row is missing."));
    if (event.getStatus() != NotificationOutboxStatus.PROCESSING) {
      throw new IllegalStateException("Notification outbox row is not claimed for delivery.");
    }
    return event;
  }
}
