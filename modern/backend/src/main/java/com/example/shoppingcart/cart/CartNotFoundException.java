package com.example.shoppingcart.cart;

public class CartNotFoundException extends RuntimeException {
  public CartNotFoundException() {
    super("The active cart was not found.");
  }
}
