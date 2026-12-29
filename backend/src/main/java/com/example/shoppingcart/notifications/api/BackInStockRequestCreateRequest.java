package com.example.shoppingcart.notifications.api;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record BackInStockRequestCreateRequest(@NotNull UUID productId) {}
