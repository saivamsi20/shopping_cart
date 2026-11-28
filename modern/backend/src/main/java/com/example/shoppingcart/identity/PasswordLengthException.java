package com.example.shoppingcart.identity;

public class PasswordLengthException extends RuntimeException {
  public PasswordLengthException() {
    super("Password exceeds the maximum supported length.");
  }
}
