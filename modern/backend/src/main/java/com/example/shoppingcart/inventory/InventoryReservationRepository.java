package com.example.shoppingcart.inventory;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InventoryReservationRepository
    extends JpaRepository<InventoryReservationEntity, UUID> {
  List<InventoryReservationEntity> findAllByReservationIdOrderByProductIdAsc(UUID reservationId);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query(
      "select reservation from InventoryReservationEntity reservation "
          + "where reservation.reservationId = :reservationId "
          + "order by reservation.productId")
  List<InventoryReservationEntity> lockAllByReservationId(
      @Param("reservationId") UUID reservationId);

  @Query(
      "select distinct reservation.productId from InventoryReservationEntity reservation "
          + "where reservation.status = :status and reservation.expiresAt <= :now")
  Set<UUID> findExpiredProductIds(
      @Param("status") InventoryReservationStatus status, @Param("now") Instant now);

  @Query(
      "select distinct reservation.productId from InventoryReservationEntity reservation "
          + "where reservation.status = :status and reservation.expiresAt <= :now "
          + "and reservation.productId in :productIds")
  Set<UUID> findExpiredProductIdsForProducts(
      @Param("status") InventoryReservationStatus status,
      @Param("now") Instant now,
      @Param("productIds") Collection<UUID> productIds);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query(
      "select reservation from InventoryReservationEntity reservation "
          + "where reservation.status = :status and reservation.expiresAt <= :now "
          + "and reservation.productId in :productIds "
          + "order by reservation.productId, reservation.id")
  List<InventoryReservationEntity> lockExpiredForProducts(
      @Param("status") InventoryReservationStatus status,
      @Param("now") Instant now,
      @Param("productIds") Collection<UUID> productIds);
}
