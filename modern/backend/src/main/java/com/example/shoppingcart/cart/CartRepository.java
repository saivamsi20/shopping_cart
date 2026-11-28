package com.example.shoppingcart.cart;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CartRepository extends JpaRepository<CartEntity, UUID> {
  Optional<CartEntity> findByUser_IdAndStatus(UUID userId, CartStatus status);
}
