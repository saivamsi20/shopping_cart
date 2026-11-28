package com.example.shoppingcart.orders.api;

import com.example.shoppingcart.identity.UserPrincipal;
import com.example.shoppingcart.orders.OrderService;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/orders")
public class OrderController {
  private final OrderService orderService;

  public OrderController(OrderService orderService) {
    this.orderService = orderService;
  }

  @GetMapping
  public OrderPageResponse<OrderSummaryResponse> orders(
      @AuthenticationPrincipal UserPrincipal principal,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size) {
    return orderService.customerOrders(principal.getId(), page, size);
  }

  @GetMapping("/{orderId}")
  public OrderDetailResponse order(
      @AuthenticationPrincipal UserPrincipal principal, @PathVariable UUID orderId) {
    return orderService.customerOrder(principal.getId(), orderId);
  }
}
