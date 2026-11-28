package com.example.shoppingcart.orders;

public class CheckoutConflictException extends RuntimeException {
  public CheckoutConflictException(String message) {
    super(message);
  }
}
