package com.example.shoppingcart.orders;

public class InvalidOrderRequestException extends RuntimeException {
  public InvalidOrderRequestException(String message) {
    super(message);
  }
}
