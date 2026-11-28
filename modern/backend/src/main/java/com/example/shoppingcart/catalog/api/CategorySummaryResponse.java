package com.example.shoppingcart.catalog.api;

import java.util.UUID;

public record CategorySummaryResponse(UUID id, String slug, String name) {}
