package com.example.shoppingcart.orders;

public class CheckoutProductNotFoundException extends RuntimeException {
  public CheckoutProductNotFoundException() {
    super("A cart product was not found.");
  }
}
