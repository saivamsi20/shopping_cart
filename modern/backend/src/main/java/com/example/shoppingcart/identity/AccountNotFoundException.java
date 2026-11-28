package com.example.shoppingcart.identity;

public class AccountNotFoundException extends RuntimeException {
  public AccountNotFoundException() {
    super("Account was not found.");
  }
}
