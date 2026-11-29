package com.example.shoppingcart.orders.payment;

public class PaymentProviderUnavailableException extends RuntimeException {
  public PaymentProviderUnavailableException() {
    super("The payment provider is temporarily unavailable. Please retry this checkout.");
  }
}
