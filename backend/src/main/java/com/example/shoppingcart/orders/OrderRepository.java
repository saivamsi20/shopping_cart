package com.example.shoppingcart.orders;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrderRepository extends JpaRepository<OrderEntity, UUID> {
  Optional<OrderEntity> findByUser_IdAndIdempotencyKey(UUID userId, String idempotencyKey);

  Optional<OrderEntity> findByIdAndUser_Id(UUID orderId, UUID userId);

  Page<OrderEntity> findAllByUser_Id(UUID userId, Pageable pageable);

  Page<OrderEntity> findAllByStatus(OrderStatus status, Pageable pageable);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select purchase from OrderEntity purchase where purchase.id = :orderId")
  Optional<OrderEntity> lockById(@Param("orderId") UUID orderId);
}
