package com.example.shoppingcart.catalog;

public class InvalidCatalogQueryException extends RuntimeException {
  public InvalidCatalogQueryException(String message) {
    super(message);
  }
}
