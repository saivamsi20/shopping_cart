package com.example.shoppingcart.orders;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentRecordRepository extends JpaRepository<PaymentRecordEntity, UUID> {
  Optional<PaymentRecordEntity> findByOrder_Id(UUID orderId);

  List<PaymentRecordEntity> findAllByOrder_IdIn(List<UUID> orderIds);
}
