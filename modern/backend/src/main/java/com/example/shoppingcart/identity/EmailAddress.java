package com.example.shoppingcart.identity;

import java.util.Locale;

public final class EmailAddress {
  private EmailAddress() {}

  public static String normalize(String email) {
    return email.trim().toLowerCase(Locale.ROOT);
  }
}
