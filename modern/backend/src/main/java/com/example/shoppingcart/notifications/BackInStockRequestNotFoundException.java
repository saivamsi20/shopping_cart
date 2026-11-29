package com.example.shoppingcart.notifications;

public class BackInStockRequestNotFoundException extends RuntimeException {
  public BackInStockRequestNotFoundException() {
    super("The back-in-stock request was not found.");
  }
}
