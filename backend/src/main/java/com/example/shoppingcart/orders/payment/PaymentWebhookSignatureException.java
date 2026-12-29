package com.example.shoppingcart.orders.payment;

public class PaymentWebhookSignatureException extends RuntimeException {
  public PaymentWebhookSignatureException() {
    super("The payment notification signature is invalid.");
  }
}
