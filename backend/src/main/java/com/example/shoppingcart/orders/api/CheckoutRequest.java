package com.example.shoppingcart.orders.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

public record CheckoutRequest(@NotNull @Valid ShippingAddress shippingAddress) {}
