package com.example.shoppingcart.notifications;

import com.example.shoppingcart.catalog.ProductEntity;
import com.example.shoppingcart.identity.UserRepository;
import com.example.shoppingcart.orders.OrderItemRepository;
import com.example.shoppingcart.orders.OrderRepository;
import java.math.RoundingMode;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationEmailContentService {
  private final OrderRepository orderRepository;
  private final OrderItemRepository orderItemRepository;
  private final BackInStockRequestRepository backInStockRequestRepository;
  private final UserRepository userRepository;
  private final NotificationEmailTemplateService templateService;

  public NotificationEmailContentService(
      OrderRepository orderRepository,
      OrderItemRepository orderItemRepository,
      BackInStockRequestRepository backInStockRequestRepository,
      UserRepository userRepository,
      NotificationEmailTemplateService templateService) {
    this.orderRepository = orderRepository;
    this.orderItemRepository = orderItemRepository;
    this.backInStockRequestRepository = backInStockRequestRepository;
    this.userRepository = userRepository;
    this.templateService = templateService;
  }

  @Transactional(readOnly = true)
  public Optional<NotificationEmail> create(NotificationDelivery delivery) {
    return switch (delivery.eventType()) {
      case "ACCOUNT_REGISTERED" -> accountRegistered(delivery.aggregateId());
      case "ORDER_CONFIRMED" -> orderConfirmed(delivery.aggregateId());
      case "ORDER_SHIPPED" -> orderShipped(delivery.aggregateId());
      case "BACK_IN_STOCK" -> backInStock(delivery.aggregateId());
      default -> throw new IllegalArgumentException("Unsupported notification event type.");
    };
  }

  private Optional<NotificationEmail> accountRegistered(UUID userId) {
    return userRepository
        .findById(userId)
        .map(user -> templateService.accountRegistered(user.getEmail(), user.getFullName()));
  }

  private Optional<NotificationEmail> orderConfirmed(UUID orderId) {
    return orderRepository
        .findById(orderId)
        .map(order -> {
          String items =
              orderItemRepository.findAllByOrder_IdOrderByCreatedAtAsc(orderId).stream()
                  .map(item -> item.getQuantity() + " × " + item.getProductName())
                  .collect(Collectors.joining("\n"));
          String total =
              order.getTotalAmount().setScale(2, RoundingMode.UNNECESSARY)
                  + " "
                  + order.getCurrency();
          return templateService.orderConfirmed(
              order.getUser().getEmail(),
              order.getUser().getFullName(),
              orderId.toString(),
              items,
              total);
        });
  }

  private Optional<NotificationEmail> orderShipped(UUID orderId) {
    return orderRepository
        .findById(orderId)
        .map(order ->
            templateService.orderShipped(
                order.getUser().getEmail(), order.getUser().getFullName(), orderId.toString()));
  }

  private Optional<NotificationEmail> backInStock(UUID requestId) {
    return backInStockRequestRepository
        .findById(requestId)
        .filter(request -> request.getStatus() == BackInStockStatus.ACTIVE)
        .filter(request -> request.getUser() != null)
        .map(request -> {
          ProductEntity product = request.getProduct();
          return templateService.backInStock(
              request.getEmail(),
              request.getUser().getFullName(),
              product.getName(),
              product.getSlug());
        });
  }
}
