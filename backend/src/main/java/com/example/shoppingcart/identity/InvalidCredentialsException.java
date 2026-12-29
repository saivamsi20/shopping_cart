package com.example.shoppingcart.identity;

public class InvalidCredentialsException extends RuntimeException {
  public InvalidCredentialsException() {
    super("Email or password is incorrect.");
  }
}
