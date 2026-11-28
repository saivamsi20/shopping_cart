package com.example.shoppingcart.inventory;

public class InventoryConflictException extends RuntimeException {
  public InventoryConflictException(String message) {
    super(message);
  }
}
