package com.example.shoppingcart.orders.api;

import com.example.shoppingcart.orders.OrderStatus;
import com.example.shoppingcart.orders.OrderStatusChangeSource;
import java.time.Instant;

public record OrderStatusHistoryResponse(
    OrderStatus fromStatus,
    OrderStatus toStatus,
    OrderStatusChangeSource changeSource,
    Instant changedAt) {}
