package com.example.shoppingcart.notifications;

import com.example.shoppingcart.orders.OrderEntity;
import com.example.shoppingcart.orders.OrderStatus;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationOutboxService {
  private final NotificationOutboxRepository outboxRepository;

  public NotificationOutboxService(NotificationOutboxRepository outboxRepository) {
    this.outboxRepository = outboxRepository;
  }

  @Transactional(propagation = Propagation.MANDATORY)
  public void recordOrderStatusEvent(OrderEntity order, OrderStatus status) {
    String eventType =
        switch (status) {
          case CONFIRMED -> "ORDER_CONFIRMED";
          case SHIPPED -> "ORDER_SHIPPED";
          default -> null;
        };
    if (eventType == null) {
      return;
    }
    UUID orderId = order.getId();
    String payload = "{\"orderId\":\"" + orderId + "\",\"status\":\"" + status + "\"}";
    outboxRepository.insertIfAbsent(UUID.randomUUID(), eventType, "ORDER", orderId, payload);
  }

  @Transactional(propagation = Propagation.MANDATORY)
  public void recordBackInStockEvents(List<BackInStockRequestEntity> requests) {
    requests.forEach(request -> {
      UUID requestId = request.getId();
      String payload = "{\"requestId\":\"" + requestId + "\"}";
      outboxRepository.insertIfAbsent(
          UUID.randomUUID(), "BACK_IN_STOCK", "BACK_IN_STOCK_REQUEST", requestId, payload);
    });
  }

  @Transactional(propagation = Propagation.MANDATORY)
  public void recordAccountRegistered(UUID userId) {
    outboxRepository.insertIfAbsent(
        UUID.randomUUID(), "ACCOUNT_REGISTERED", "USER", userId, "{\"userId\":\"" + userId + "\"}");
  }
}
