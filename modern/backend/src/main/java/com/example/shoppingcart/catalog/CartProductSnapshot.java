package com.example.shoppingcart.catalog;

import java.math.BigDecimal;
import java.util.UUID;

public record CartProductSnapshot(
    UUID id,
    String slug,
    String name,
    BigDecimal price,
    String currency,
    boolean availableForSale) {}
