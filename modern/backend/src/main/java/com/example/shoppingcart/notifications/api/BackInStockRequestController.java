package com.example.shoppingcart.notifications.api;

import com.example.shoppingcart.identity.UserPrincipal;
import com.example.shoppingcart.notifications.BackInStockRequestService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/back-in-stock-requests")
public class BackInStockRequestController {
  private final BackInStockRequestService requestService;

  public BackInStockRequestController(BackInStockRequestService requestService) {
    this.requestService = requestService;
  }

  @PostMapping
  public ResponseEntity<BackInStockRequestResponse> register(
      @AuthenticationPrincipal UserPrincipal principal,
      @Valid @RequestBody BackInStockRequestCreateRequest request) {
    var result = requestService.register(principal.getId(), request.productId());
    HttpStatus status = result.created() ? HttpStatus.CREATED : HttpStatus.OK;
    return ResponseEntity.status(status)
        .location(URI.create("/api/back-in-stock-requests/" + result.requestId()))
        .body(BackInStockRequestResponse.from(result));
  }

  @GetMapping("/{requestId}")
  public BackInStockRequestResponse get(
      @AuthenticationPrincipal UserPrincipal principal, @PathVariable UUID requestId) {
    return BackInStockRequestResponse.from(requestService.get(principal.getId(), requestId));
  }

  @DeleteMapping("/{requestId}")
  public ResponseEntity<Void> cancel(
      @AuthenticationPrincipal UserPrincipal principal, @PathVariable UUID requestId) {
    requestService.cancel(principal.getId(), requestId);
    return ResponseEntity.noContent().build();
  }
}
