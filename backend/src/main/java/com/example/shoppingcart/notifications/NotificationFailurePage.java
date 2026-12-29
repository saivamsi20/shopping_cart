package com.example.shoppingcart.notifications;

import java.util.List;

public record NotificationFailurePage(
    List<NotificationFailureResponse> items,
    int page,
    int size,
    long totalElements,
    int totalPages) {
  public NotificationFailurePage {
    items = List.copyOf(items);
  }
}
