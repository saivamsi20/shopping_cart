package com.example.shoppingcart.inventory;

public class InventoryNotFoundException extends RuntimeException {
  public InventoryNotFoundException() {
    super("Inventory was not found.");
  }
}
