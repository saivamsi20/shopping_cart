package com.example.shoppingcart.orders;

public class OrderNotFoundException extends RuntimeException {
  public OrderNotFoundException() {
    super("The order was not found.");
  }
}
