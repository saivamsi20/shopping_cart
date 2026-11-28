package com.example.shoppingcart.orders.api;

import com.example.shoppingcart.orders.OrderStatus;
import com.example.shoppingcart.orders.PaymentStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record OrderSummaryResponse(
    UUID orderId,
    OrderStatus orderStatus,
    PaymentStatus paymentStatus,
    BigDecimal totalAmount,
    String currency,
    int itemCount,
    Instant createdAt,
    Instant updatedAt) {}
