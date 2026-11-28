package com.example.shoppingcart.catalog.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record CategoryUpsertRequest(
    @NotBlank @Size(max = 120) @Pattern(regexp = "[A-Za-z0-9]+(?:-[A-Za-z0-9]+)*") String slug,
    @NotBlank @Size(max = 120) String name,
    @Size(max = 2000) String description,
    UUID parentId,
    Boolean active) {}
