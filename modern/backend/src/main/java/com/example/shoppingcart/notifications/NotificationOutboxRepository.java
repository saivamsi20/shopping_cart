package com.example.shoppingcart.notifications;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationOutboxRepository
    extends JpaRepository<NotificationOutboxEntity, UUID> {
  List<NotificationOutboxEntity> findAllByAggregateTypeAndAggregateIdOrderByCreatedAtAsc(
      String aggregateType, UUID aggregateId);
}
