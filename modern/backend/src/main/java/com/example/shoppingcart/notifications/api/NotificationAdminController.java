package com.example.shoppingcart.notifications.api;

import com.example.shoppingcart.notifications.NotificationFailurePage;
import com.example.shoppingcart.notifications.NotificationFailureService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/notifications")
public class NotificationAdminController {
  private final NotificationFailureService failureService;

  public NotificationAdminController(NotificationFailureService failureService) {
    this.failureService = failureService;
  }

  @GetMapping("/failed")
  public NotificationFailurePage failed(
      @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
    return failureService.listFailed(page, size);
  }
}
