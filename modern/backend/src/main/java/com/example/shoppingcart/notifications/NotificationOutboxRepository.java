package com.example.shoppingcart.notifications;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationOutboxRepository
    extends JpaRepository<NotificationOutboxEntity, UUID> {
  List<NotificationOutboxEntity> findAllByAggregateTypeAndAggregateIdOrderByCreatedAtAsc(
      String aggregateType, UUID aggregateId);

  Page<NotificationOutboxEntity> findAllByStatusOrderByCreatedAtDesc(
      NotificationOutboxStatus status, Pageable pageable);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select event from NotificationOutboxEntity event where event.id = :eventId")
  Optional<NotificationOutboxEntity> lockById(@Param("eventId") UUID eventId);

  @Query(
      value =
          """
          SELECT * FROM notification_outbox
          WHERE (status = 'PENDING' AND next_attempt_at <= :now)
             OR (status = 'PROCESSING' AND claimed_at <= :claimExpiredBefore)
          ORDER BY created_at, id
          LIMIT :batchSize
          FOR UPDATE SKIP LOCKED
          """,
      nativeQuery = true)
  List<NotificationOutboxEntity> lockDueForDelivery(
      @Param("now") Instant now,
      @Param("claimExpiredBefore") Instant claimExpiredBefore,
      @Param("batchSize") int batchSize);

  @Modifying
  @Query(
      value =
          """
          INSERT INTO notification_outbox (
              id, event_type, aggregate_type, aggregate_id, payload,
              status, attempt_count, next_attempt_at, created_at, updated_at
          ) VALUES (
              :id, :eventType, :aggregateType, :aggregateId, :payload,
              'PENDING', 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
          )
          ON CONFLICT (event_type, aggregate_type, aggregate_id) DO NOTHING
          """,
      nativeQuery = true)
  int insertIfAbsent(
      @Param("id") UUID id,
      @Param("eventType") String eventType,
      @Param("aggregateType") String aggregateType,
      @Param("aggregateId") UUID aggregateId,
      @Param("payload") String payload);
}
