package com.example.shoppingcart.orders.payment;

import java.time.Instant;

public record PaymentOutcome(
    boolean approved,
    String providerReference,
    String providerPaymentId,
    String checkoutUrl,
    Instant checkoutExpiresAt) {
  public PaymentOutcome(boolean approved, String providerReference) {
    this(approved, providerReference, null, null, null);
  }

  public static PaymentOutcome checkoutLink(
      String providerReference, String checkoutUrl, Instant checkoutExpiresAt) {
    return new PaymentOutcome(false, providerReference, null, checkoutUrl, checkoutExpiresAt);
  }
}
