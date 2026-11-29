package com.example.shoppingcart.orders.payment;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PaymentCommand(
    UUID orderId,
    String idempotencyKey,
    BigDecimal amount,
    String currency,
    Instant reservationExpiresAt) {}
