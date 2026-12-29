package com.example.shoppingcart.orders.api;

import com.example.shoppingcart.identity.UserPrincipal;
import com.example.shoppingcart.orders.OrderService;
import com.example.shoppingcart.orders.OrderStatus;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/orders")
public class AdminOrderController {
  private final OrderService orderService;

  public AdminOrderController(OrderService orderService) {
    this.orderService = orderService;
  }

  @GetMapping
  public OrderPageResponse<OrderSummaryResponse> orders(
      @RequestParam(required = false) OrderStatus status,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size) {
    return orderService.adminOrders(status, page, size);
  }

  @GetMapping("/{orderId}")
  public OrderDetailResponse order(@PathVariable UUID orderId) {
    return orderService.adminOrder(orderId);
  }

  @PutMapping("/{orderId}/status")
  public OrderDetailResponse updateStatus(
      @AuthenticationPrincipal UserPrincipal principal,
      @PathVariable UUID orderId,
      @Valid @RequestBody OrderStatusUpdateRequest request) {
    return orderService.updateStatus(orderId, principal.getId(), request.status());
  }
}
