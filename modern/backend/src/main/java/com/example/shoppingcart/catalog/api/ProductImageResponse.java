package com.example.shoppingcart.catalog.api;

import java.util.UUID;

public record ProductImageResponse(
    UUID id, String url, String altText, String contentType, int displayOrder) {}
