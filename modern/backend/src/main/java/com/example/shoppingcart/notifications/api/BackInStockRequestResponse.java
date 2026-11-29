package com.example.shoppingcart.notifications.api;

import com.example.shoppingcart.notifications.BackInStockRegistrationResult;
import com.example.shoppingcart.notifications.BackInStockStatus;
import java.time.Instant;
import java.util.UUID;

public record BackInStockRequestResponse(
    UUID requestId, UUID productId, BackInStockStatus status, Instant createdAt) {
  public static BackInStockRequestResponse from(BackInStockRegistrationResult result) {
    return new BackInStockRequestResponse(
        result.requestId(), result.productId(), result.status(), result.createdAt());
  }
}
