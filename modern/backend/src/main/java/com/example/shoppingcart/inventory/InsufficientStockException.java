package com.example.shoppingcart.inventory;

public class InsufficientStockException extends RuntimeException {
  public InsufficientStockException() {
    super("There is not enough stock available.");
  }
}
