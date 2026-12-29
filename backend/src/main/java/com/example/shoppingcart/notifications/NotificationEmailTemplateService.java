package com.example.shoppingcart.notifications;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

@Service
public class NotificationEmailTemplateService {
  public NotificationEmail accountRegistered(String recipient, String customerName) {
    return new NotificationEmail(
        recipient,
        "Welcome to the shopping cart",
        render("account-registered.txt", Map.of("customerName", customerName)));
  }

  public NotificationEmail orderConfirmed(
      String recipient, String customerName, String orderId, String items, String total) {
    return new NotificationEmail(
        recipient,
        "Order confirmed: " + orderId,
        render(
            "order-confirmed.txt",
            Map.of(
                "customerName", customerName,
                "orderId", orderId,
                "items", items,
                "total", total)));
  }

  public NotificationEmail orderShipped(String recipient, String customerName, String orderId) {
    return new NotificationEmail(
        recipient,
        "Your order has shipped: " + orderId,
        render("order-shipped.txt", Map.of("customerName", customerName, "orderId", orderId)));
  }

  public NotificationEmail backInStock(
      String recipient, String customerName, String productName, String productSlug) {
    return new NotificationEmail(
        recipient,
        "Back in stock: " + productName,
        render(
            "back-in-stock.txt",
            Map.of(
                "customerName", customerName,
                "productName", productName,
                "productSlug", productSlug)));
  }

  private String render(String templateName, Map<String, String> values) {
    String template;
    try (var input = new ClassPathResource("email/" + templateName).getInputStream()) {
      template = new String(input.readAllBytes(), StandardCharsets.UTF_8);
    } catch (IOException exception) {
      throw new IllegalStateException(
          "A notification email template could not be loaded.", exception);
    }
    for (Map.Entry<String, String> value : values.entrySet()) {
      template = template.replace("{{" + value.getKey() + "}}", value.getValue());
    }
    if (template.contains("{{")) {
      throw new IllegalStateException(
          "A notification email template contains an unresolved value.");
    }
    return template;
  }
}
