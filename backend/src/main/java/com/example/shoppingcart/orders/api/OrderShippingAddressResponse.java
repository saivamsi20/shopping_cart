package com.example.shoppingcart.orders.api;

public record OrderShippingAddressResponse(
    String recipient,
    String addressLine1,
    String addressLine2,
    String city,
    String region,
    String postalCode,
    String countryCode) {}
