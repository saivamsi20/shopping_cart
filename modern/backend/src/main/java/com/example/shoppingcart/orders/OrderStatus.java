package com.example.shoppingcart.orders;

public enum OrderStatus {
  PENDING_PAYMENT,
  CONFIRMED,
  PROCESSING,
  SHIPPED,
  DELIVERED,
  CANCELLED,
  PAYMENT_FAILED,
  PAYMENT_REVIEW
}
