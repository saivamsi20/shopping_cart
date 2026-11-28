package com.example.shoppingcart.catalog.api;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record ProductSummaryResponse(
    UUID id,
    String slug,
    String name,
    String brand,
    BigDecimal price,
    String currency,
    boolean inStock,
    CategorySummaryResponse category,
    List<ProductImageResponse> images) {}
