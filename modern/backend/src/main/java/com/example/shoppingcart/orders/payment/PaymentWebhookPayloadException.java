package com.example.shoppingcart.orders.payment;

public class PaymentWebhookPayloadException extends RuntimeException {
  public PaymentWebhookPayloadException() {
    super("The payment notification payload is invalid.");
  }
}
