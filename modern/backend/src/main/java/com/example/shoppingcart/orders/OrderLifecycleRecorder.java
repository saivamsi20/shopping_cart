package com.example.shoppingcart.orders;

import com.example.shoppingcart.notifications.NotificationOutboxService;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderLifecycleRecorder {
  private final OrderStatusHistoryRepository historyRepository;
  private final NotificationOutboxService notificationOutboxService;

  public OrderLifecycleRecorder(
      OrderStatusHistoryRepository historyRepository,
      NotificationOutboxService notificationOutboxService) {
    this.historyRepository = historyRepository;
    this.notificationOutboxService = notificationOutboxService;
  }

  @Transactional(propagation = Propagation.MANDATORY)
  public void recordStatusChange(
      OrderEntity order,
      OrderStatus fromStatus,
      OrderStatus toStatus,
      UUID actorUserId,
      OrderStatusChangeSource source) {
    historyRepository.save(
        new OrderStatusHistoryEntity(order, fromStatus, toStatus, actorUserId, source));
    notificationOutboxService.recordOrderStatusEvent(order, toStatus);
  }
}
