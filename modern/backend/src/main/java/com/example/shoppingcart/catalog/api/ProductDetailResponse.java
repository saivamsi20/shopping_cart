package com.example.shoppingcart.catalog.api;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record ProductDetailResponse(
    UUID id,
    String slug,
    String name,
    String description,
    String brand,
    BigDecimal price,
    String currency,
    boolean inStock,
    CategorySummaryResponse category,
    List<ProductAttributeResponse> attributes,
    List<ProductImageResponse> images) {}
