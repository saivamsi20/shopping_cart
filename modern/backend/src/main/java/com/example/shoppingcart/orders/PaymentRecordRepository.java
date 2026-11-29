package com.example.shoppingcart.orders;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PaymentRecordRepository extends JpaRepository<PaymentRecordEntity, UUID> {
  Optional<PaymentRecordEntity> findByOrder_Id(UUID orderId);

  Optional<PaymentRecordEntity> findByProviderAndProviderReference(
      String provider, String providerReference);

  List<PaymentRecordEntity> findAllByOrder_IdIn(List<UUID> orderIds);

  @Query(
      "select payment.order.id from PaymentRecordEntity payment "
          + "where payment.status = :status and payment.expiresAt <= :now "
          + "order by payment.expiresAt")
  Page<UUID> findExpiredPendingOrderIds(
      @Param("status") PaymentStatus status, @Param("now") Instant now, Pageable pageable);
}
