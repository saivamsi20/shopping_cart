package com.example.shoppingcart.notifications;

import java.time.Instant;
import java.util.UUID;

public record BackInStockRegistrationResult(
    UUID requestId, UUID productId, BackInStockStatus status, Instant createdAt, boolean created) {}
