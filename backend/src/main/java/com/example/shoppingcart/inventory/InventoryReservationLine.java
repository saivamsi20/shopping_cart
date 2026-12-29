package com.example.shoppingcart.inventory;

import java.util.UUID;

public record InventoryReservationLine(UUID productId, int quantity) {}
