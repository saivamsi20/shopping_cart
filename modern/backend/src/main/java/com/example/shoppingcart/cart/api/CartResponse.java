package com.example.shoppingcart.cart.api;

import java.util.List;
import java.util.UUID;

public record CartResponse(UUID id, List<CartItemResponse> items) {}
