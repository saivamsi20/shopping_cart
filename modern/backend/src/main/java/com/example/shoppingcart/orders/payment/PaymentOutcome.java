package com.example.shoppingcart.orders.payment;

public record PaymentOutcome(boolean approved, String providerReference) {}
