package com.example.shoppingcart.catalog.api;

import com.example.shoppingcart.catalog.ProductStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record ProductUpsertRequest(
    @NotBlank @Size(max = 80) @Pattern(regexp = "[A-Za-z0-9._-]+") String sku,
    @NotBlank @Size(max = 160) @Pattern(regexp = "[A-Za-z0-9]+(?:-[A-Za-z0-9]+)*") String slug,
    @NotBlank @Size(max = 180) String name,
    @Size(max = 6000) String description,
    @Size(max = 120) String brand,
    @NotNull @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal price,
    @NotBlank @Pattern(regexp = "(?i)[A-Z]{3}") String currency,
    @NotNull ProductStatus status,
    UUID categoryId,
    @Size(max = 40) List<@Valid ProductAttributeRequest> attributes) {}
