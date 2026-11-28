package com.example.shoppingcart.cart.api;

import java.math.BigDecimal;
import java.util.UUID;

public record CartItemResponse(
    UUID productId,
    String slug,
    String name,
    int quantity,
    BigDecimal unitPrice,
    String currency,
    BigDecimal lineTotal,
    int availableQuantity,
    boolean purchasable,
    boolean stockSufficient) {}
