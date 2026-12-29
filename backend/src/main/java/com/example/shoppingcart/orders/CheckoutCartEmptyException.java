package com.example.shoppingcart.orders;

public class CheckoutCartEmptyException extends RuntimeException {
  public CheckoutCartEmptyException() {
    super("Add at least one available item to the cart before checkout.");
  }
}
