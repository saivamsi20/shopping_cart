package com.example.shoppingcart.notifications;

import java.time.Instant;
import java.util.UUID;

public record NotificationFailureResponse(
    UUID id, String eventType, int attempts, String errorCode, Instant createdAt) {
  public static NotificationFailureResponse from(NotificationOutboxEntity event) {
    return new NotificationFailureResponse(
        event.getId(),
        event.getEventType(),
        event.getAttemptCount(),
        event.getLastError(),
        event.getCreatedAt());
  }
}
