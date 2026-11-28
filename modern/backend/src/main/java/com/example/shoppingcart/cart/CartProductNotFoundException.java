package com.example.shoppingcart.cart;

public class CartProductNotFoundException extends RuntimeException {
  public CartProductNotFoundException() {
    super("The product was not found.");
  }
}
