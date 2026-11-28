package com.example.shoppingcart.orders;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderItemRepository extends JpaRepository<OrderItemEntity, UUID> {
  List<OrderItemEntity> findAllByOrder_IdOrderByCreatedAtAsc(UUID orderId);

  List<OrderItemEntity> findAllByOrder_IdIn(List<UUID> orderIds);
}
