package com.example.shoppingcart.notifications;

public class BackInStockProductUnavailableException extends RuntimeException {
  public BackInStockProductUnavailableException() {
    super("Back-in-stock alerts are available only for active products that are out of stock.");
  }
}
