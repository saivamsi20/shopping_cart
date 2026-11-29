package com.example.shoppingcart.notifications;

public class InvalidNotificationPageException extends RuntimeException {
  public InvalidNotificationPageException() {
    super("Notification failure pages must use a non-negative page and a size from 1 to 100.");
  }
}
