package com.example.shoppingcart.inventory.api;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record InventoryUpdateRequest(@NotNull @Min(0) Integer quantityOnHand) {}
