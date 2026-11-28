package com.example.shoppingcart.inventory;

import java.time.Instant;
import java.util.UUID;

public record InventoryReservationReceipt(UUID reservationId, Instant expiresAt) {}
