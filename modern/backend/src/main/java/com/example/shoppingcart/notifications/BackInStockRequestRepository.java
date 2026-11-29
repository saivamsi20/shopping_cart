package com.example.shoppingcart.notifications;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BackInStockRequestRepository
    extends JpaRepository<BackInStockRequestEntity, UUID> {
  Optional<BackInStockRequestEntity> findByProduct_IdAndEmailIgnoreCaseAndStatus(
      UUID productId, String email, BackInStockStatus status);

  List<BackInStockRequestEntity> findAllByProduct_IdAndStatusOrderByCreatedAtAsc(
      UUID productId, BackInStockStatus status);

  Optional<BackInStockRequestEntity> findByIdAndUser_Id(UUID requestId, UUID userId);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select request from BackInStockRequestEntity request where request.id = :requestId")
  Optional<BackInStockRequestEntity> lockById(@Param("requestId") UUID requestId);

  @Modifying
  @Query(
      value =
          """
          INSERT INTO back_in_stock_requests (
              id, product_id, user_id, email, status, created_at, updated_at
          ) VALUES (
              :id, :productId, :userId, :email, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
          )
          ON CONFLICT (product_id, LOWER(email)) WHERE status = 'ACTIVE' DO NOTHING
          """,
      nativeQuery = true)
  int insertActiveIfAbsent(
      @Param("id") UUID id,
      @Param("productId") UUID productId,
      @Param("userId") UUID userId,
      @Param("email") String email);
}
