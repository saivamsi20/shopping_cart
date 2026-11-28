package com.example.shoppingcart.cart;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CartItemRepository extends JpaRepository<CartItemEntity, UUID> {
  List<CartItemEntity> findAllByCart_IdOrderByCreatedAtAsc(UUID cartId);

  Optional<CartItemEntity> findByCart_IdAndProductId(UUID cartId, UUID productId);

  void deleteByCart_IdAndProductId(UUID cartId, UUID productId);
}
