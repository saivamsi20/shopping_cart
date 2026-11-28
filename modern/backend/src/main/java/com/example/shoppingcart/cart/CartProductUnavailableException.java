package com.example.shoppingcart.cart;

public class CartProductUnavailableException extends RuntimeException {
  public CartProductUnavailableException() {
    super("This product is not currently available for sale.");
  }
}
