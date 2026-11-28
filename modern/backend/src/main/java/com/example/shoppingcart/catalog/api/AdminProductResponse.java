package com.example.shoppingcart.catalog.api;

import com.example.shoppingcart.catalog.ProductStatus;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record AdminProductResponse(
    UUID id,
    String sku,
    String slug,
    String name,
    String description,
    String brand,
    BigDecimal price,
    String currency,
    ProductStatus status,
    UUID categoryId,
    List<ProductAttributeResponse> attributes,
    List<ProductImageResponse> images) {}
