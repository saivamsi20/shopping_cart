package com.example.shoppingcart.catalog;

public class CatalogNotFoundException extends RuntimeException {
  public CatalogNotFoundException() {
    super("Catalog resource not found");
  }
}
