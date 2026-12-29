package com.example.shoppingcart.inventory;

public class InvalidInventoryRequestException extends RuntimeException {
  public InvalidInventoryRequestException(String message) {
    super(message);
  }
}
