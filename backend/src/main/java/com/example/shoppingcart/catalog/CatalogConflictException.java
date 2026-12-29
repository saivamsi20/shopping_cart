package com.example.shoppingcart.catalog;

public class CatalogConflictException extends RuntimeException {
  public CatalogConflictException() {
    super("Catalog resource conflicts with existing data");
  }

  public CatalogConflictException(Throwable cause) {
    super("Catalog resource conflicts with existing data", cause);
  }
}
