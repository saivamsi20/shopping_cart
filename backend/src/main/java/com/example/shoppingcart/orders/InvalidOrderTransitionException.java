package com.example.shoppingcart.orders;

public class InvalidOrderTransitionException extends RuntimeException {
  public InvalidOrderTransitionException(OrderStatus fromStatus, OrderStatus toStatus) {
    super("Order cannot transition from " + fromStatus + " to " + toStatus + ".");
  }
}
