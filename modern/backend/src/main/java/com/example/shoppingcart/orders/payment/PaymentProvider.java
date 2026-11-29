package com.example.shoppingcart.orders.payment;

public interface PaymentProvider {
  String providerCode();

  default boolean supportsCurrency(String currency) {
    return true;
  }

  PaymentOutcome process(PaymentCommand command);
}
