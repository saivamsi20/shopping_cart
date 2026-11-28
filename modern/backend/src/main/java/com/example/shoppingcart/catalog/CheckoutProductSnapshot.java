package com.example.shoppingcart.catalog;

import java.math.BigDecimal;
import java.util.UUID;

public record CheckoutProductSnapshot(
    UUID id,
    String sku,
    String name,
    BigDecimal price,
    String currency,
    boolean availableForSale) {}
