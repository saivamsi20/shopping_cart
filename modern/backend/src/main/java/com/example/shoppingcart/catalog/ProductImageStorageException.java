package com.example.shoppingcart.catalog;

public class ProductImageStorageException extends RuntimeException {
  public ProductImageStorageException() {
    super("Product image storage is unavailable");
  }

  public ProductImageStorageException(Throwable cause) {
    super("Product image storage is unavailable", cause);
  }
}
