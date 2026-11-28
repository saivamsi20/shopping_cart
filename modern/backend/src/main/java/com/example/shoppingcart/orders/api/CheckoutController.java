package com.example.shoppingcart.orders.api;

import com.example.shoppingcart.identity.UserPrincipal;
import com.example.shoppingcart.orders.CheckoutService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/checkout")
public class CheckoutController {
  private final CheckoutService checkoutService;

  public CheckoutController(CheckoutService checkoutService) {
    this.checkoutService = checkoutService;
  }

  @PostMapping
  public CheckoutResponse checkout(
      @AuthenticationPrincipal UserPrincipal principal,
      @RequestHeader("Idempotency-Key") String idempotencyKey,
      @Valid @RequestBody CheckoutRequest request) {
    return checkoutService.checkout(principal.getId(), idempotencyKey, request);
  }
}
