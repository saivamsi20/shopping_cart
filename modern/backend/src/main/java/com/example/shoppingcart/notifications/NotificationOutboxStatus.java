package com.example.shoppingcart.notifications;

public enum NotificationOutboxStatus {
  PENDING,
  PROCESSING,
  DELIVERED,
  FAILED,
  SUPPRESSED
}
