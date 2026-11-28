package com.example.shoppingcart.orders.api;

import java.math.BigDecimal;
import java.util.UUID;

public record OrderLineResponse(
    UUID productId,
    String productName,
    String sku,
    int quantity,
    BigDecimal unitPrice,
    BigDecimal lineTotal) {}
