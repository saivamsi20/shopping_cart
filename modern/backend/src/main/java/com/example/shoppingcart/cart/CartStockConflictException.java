package com.example.shoppingcart.cart;

public class CartStockConflictException extends RuntimeException {
  private final int availableQuantity;

  public CartStockConflictException(int availableQuantity) {
    super("Only " + availableQuantity + " units are currently available.");
    this.availableQuantity = availableQuantity;
  }

  public int getAvailableQuantity() {
    return availableQuantity;
  }
}
