package com.example.shoppingcart.notifications;

import com.example.shoppingcart.orders.OrderEntity;
import com.example.shoppingcart.orders.OrderStatus;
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
    outboxRepository.save(new NotificationOutboxEntity(eventType, "ORDER", orderId, payload));
  }
}
