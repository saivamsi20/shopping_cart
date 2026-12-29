package com.example.shoppingcart.orders;

public class InvalidCheckoutRequestException extends RuntimeException {
  public InvalidCheckoutRequestException(String message) {
    super(message);
  }
}
