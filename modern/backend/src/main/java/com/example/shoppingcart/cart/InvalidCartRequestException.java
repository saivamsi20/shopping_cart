package com.example.shoppingcart.cart;

public class InvalidCartRequestException extends RuntimeException {
  public InvalidCartRequestException(String message) {
    super(message);
  }
}
