package com.example.shoppingcart.catalog.api;

import java.util.UUID;

public record CategoryResponse(
    UUID id,
    String slug,
    String name,
    String description,
    UUID parentId,
    String parentSlug,
    boolean active) {}
