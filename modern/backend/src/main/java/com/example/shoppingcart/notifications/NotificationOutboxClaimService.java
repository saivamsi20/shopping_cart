package com.example.shoppingcart.notifications;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationOutboxClaimService {
  private final NotificationOutboxRepository outboxRepository;
  private final int batchSize;
  private final Duration claimLease;

  public NotificationOutboxClaimService(
      NotificationOutboxRepository outboxRepository,
      @Value("${app.notifications.outbox.batch-size:10}") int batchSize,
      @Value("${app.notifications.outbox.claim-lease:PT2M}") Duration claimLease) {
    this.outboxRepository = outboxRepository;
    this.batchSize = Math.max(1, batchSize);
    this.claimLease =
        claimLease.isNegative() || claimLease.isZero() ? Duration.ofMinutes(2) : claimLease;
  }

  @Transactional
  public List<NotificationDelivery> claimDue() {
    Instant now = Instant.now();
    List<NotificationOutboxEntity> due =
        outboxRepository.lockDueForDelivery(now, now.minus(claimLease), batchSize);
    due.forEach(event -> event.markProcessing(now));
    return due.stream()
        .map(event ->
            new NotificationDelivery(
                event.getId(),
                event.getEventType(),
                event.getAggregateType(),
                event.getAggregateId()))
        .toList();
  }
}
