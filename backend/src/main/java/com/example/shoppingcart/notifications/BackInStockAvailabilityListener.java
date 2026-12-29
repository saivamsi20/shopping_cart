package com.example.shoppingcart.notifications;

import com.example.shoppingcart.catalog.ProductRepository;
import com.example.shoppingcart.catalog.ProductStatus;
import com.example.shoppingcart.inventory.InventoryService;
import com.example.shoppingcart.inventory.InventoryStockAvailableEvent;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class BackInStockAvailabilityListener {
  private final BackInStockRequestRepository requestRepository;
  private final ProductRepository productRepository;
  private final InventoryService inventoryService;
  private final NotificationOutboxService outboxService;

  public BackInStockAvailabilityListener(
      BackInStockRequestRepository requestRepository,
      ProductRepository productRepository,
      InventoryService inventoryService,
      NotificationOutboxService outboxService) {
    this.requestRepository = requestRepository;
    this.productRepository = productRepository;
    this.inventoryService = inventoryService;
    this.outboxService = outboxService;
  }

  @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
  @Transactional(propagation = Propagation.MANDATORY)
  public void stockBecameAvailable(InventoryStockAvailableEvent event) {
    if (inventoryService.getInventory(event.productId()).availableQuantity() <= 0
        || productRepository
            .findById(event.productId())
            .filter(product -> product.getStatus() == ProductStatus.ACTIVE)
            .isEmpty()) {
      return;
    }
    List<BackInStockRequestEntity> activeRequests =
        requestRepository.findAllByProduct_IdAndStatusOrderByCreatedAtAsc(
            event.productId(), BackInStockStatus.ACTIVE);
    outboxService.recordBackInStockEvents(activeRequests);
  }
}
