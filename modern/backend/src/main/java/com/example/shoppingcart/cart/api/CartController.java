package com.example.shoppingcart.cart.api;

import com.example.shoppingcart.cart.CartService;
import com.example.shoppingcart.identity.UserPrincipal;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/cart")
public class CartController {
  private final CartService cartService;

  public CartController(CartService cartService) {
    this.cartService = cartService;
  }

  @GetMapping
  public CartResponse getCart(@AuthenticationPrincipal UserPrincipal principal) {
    return cartService.getCart(principal.getId());
  }

  @PostMapping("/items")
  public CartResponse addItem(
      @AuthenticationPrincipal UserPrincipal principal,
      @Valid @RequestBody AddCartItemRequest request) {
    return cartService.addItem(principal.getId(), request.productId(), request.quantity());
  }

  @PutMapping("/items/{productId}")
  public CartResponse updateItem(
      @AuthenticationPrincipal UserPrincipal principal,
      @PathVariable UUID productId,
      @Valid @RequestBody UpdateCartItemRequest request) {
    return cartService.updateItem(principal.getId(), productId, request.quantity());
  }

  @DeleteMapping("/items/{productId}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void removeItem(
      @AuthenticationPrincipal UserPrincipal principal, @PathVariable UUID productId) {
    cartService.removeItem(principal.getId(), productId);
  }
}
