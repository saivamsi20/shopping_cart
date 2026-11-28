package com.example.shoppingcart.orders.api;

import com.example.shoppingcart.orders.OrderStatus;
import jakarta.validation.constraints.NotNull;

public record OrderStatusUpdateRequest(@NotNull OrderStatus status) {}
