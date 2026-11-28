package com.example.shoppingcart.orders.payment;

public interface PaymentProvider {
  String providerCode();

  PaymentOutcome process(PaymentCommand command);
}
