package com.example.shoppingcart.inventory;

public class InventoryReservationNotFoundException extends RuntimeException {
  public InventoryReservationNotFoundException() {
    super("Inventory reservation was not found.");
  }
}
