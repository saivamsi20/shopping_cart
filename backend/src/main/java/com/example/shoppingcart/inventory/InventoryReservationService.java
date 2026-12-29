package com.example.shoppingcart.inventory;

import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InventoryReservationService {
  private final InventoryRepository inventoryRepository;
  private final InventoryReservationRepository reservationRepository;
  private final ApplicationEventPublisher eventPublisher;
  private final Duration reservationTtl;

  public InventoryReservationService(
      InventoryRepository inventoryRepository,
      InventoryReservationRepository reservationRepository,
      ApplicationEventPublisher eventPublisher,
      @Value("${app.inventory.reservation-ttl:PT15M}") Duration reservationTtl) {
    this.inventoryRepository = inventoryRepository;
    this.reservationRepository = reservationRepository;
    this.eventPublisher = eventPublisher;
    this.reservationTtl = reservationTtl;
  }

  @Transactional
  public InventoryReservationReceipt reserve(List<InventoryReservationLine> lines) {
    Map<UUID, Integer> quantities = normalizeLines(lines);
    if (reservationTtl.isZero() || reservationTtl.isNegative()) {
      throw new InvalidInventoryRequestException("Reservation duration must be positive.");
    }

    Instant now = Instant.now();
    Set<UUID> productIds = new TreeSet<>(quantities.keySet());
    expireForProducts(productIds, now);
    Map<UUID, InventoryEntity> inventories = lockInventories(productIds);

    for (Map.Entry<UUID, Integer> line : quantities.entrySet()) {
      InventoryEntity inventory = inventories.get(line.getKey());
      if (inventory == null) {
        throw new InventoryNotFoundException();
      }
      if (line.getValue() > inventory.getAvailableQuantity()) {
        throw new InsufficientStockException();
      }
    }

    UUID reservationId = UUID.randomUUID();
    Instant expiresAt = now.plus(reservationTtl);
    quantities.forEach((productId, quantity) -> {
      inventories.get(productId).reserve(quantity);
      reservationRepository.save(
          new InventoryReservationEntity(reservationId, productId, quantity, expiresAt));
    });
    reservationRepository.flush();
    return new InventoryReservationReceipt(reservationId, expiresAt);
  }

  @Transactional
  public void release(UUID reservationId) {
    List<InventoryReservationEntity> existing =
        reservationRepository.findAllByReservationIdOrderByProductIdAsc(reservationId);
    if (existing.isEmpty()) {
      throw new InventoryReservationNotFoundException();
    }
    Map<UUID, InventoryEntity> inventories =
        lockInventories(existing.stream().map(InventoryReservationEntity::getProductId).toList());
    Map<UUID, Integer> availableBefore = availableQuantities(inventories);
    List<InventoryReservationEntity> reservations =
        reservationRepository.lockAllByReservationId(reservationId);
    if (reservations.stream().anyMatch(r -> r.getStatus() == InventoryReservationStatus.CONSUMED)) {
      throw new InventoryConflictException("Consumed inventory cannot be released.");
    }

    Instant now = Instant.now();
    for (InventoryReservationEntity reservation : reservations) {
      if (reservation.getStatus() == InventoryReservationStatus.ACTIVE) {
        inventories.get(reservation.getProductId()).releaseReservation(reservation.getQuantity());
        if (reservation.getExpiresAt().isAfter(now)) {
          reservation.markReleased();
        } else {
          reservation.markExpired();
        }
      }
    }
    publishAvailabilityTransitions(inventories, availableBefore);
  }

  @Transactional
  public boolean consume(UUID reservationId) {
    List<InventoryReservationEntity> existing =
        reservationRepository.findAllByReservationIdOrderByProductIdAsc(reservationId);
    if (existing.isEmpty()) {
      throw new InventoryReservationNotFoundException();
    }
    Map<UUID, InventoryEntity> inventories =
        lockInventories(existing.stream().map(InventoryReservationEntity::getProductId).toList());
    List<InventoryReservationEntity> reservations =
        reservationRepository.lockAllByReservationId(reservationId);
    Instant now = Instant.now();

    if (reservations.stream().allMatch(r -> r.getStatus() == InventoryReservationStatus.CONSUMED)) {
      return true;
    }
    if (reservations.stream().anyMatch(r -> r.getStatus() != InventoryReservationStatus.ACTIVE)) {
      throw new InventoryConflictException("Only active inventory reservations can be consumed.");
    }
    if (reservations.stream().anyMatch(r -> !r.getExpiresAt().isAfter(now))) {
      Map<UUID, Integer> availableBefore = availableQuantities(inventories);
      reservations.forEach(reservation -> {
        inventories.get(reservation.getProductId()).releaseReservation(reservation.getQuantity());
        reservation.markExpired();
      });
      publishAvailabilityTransitions(inventories, availableBefore);
      return false;
    }

    reservations.forEach(reservation -> {
      inventories.get(reservation.getProductId()).consumeReservation(reservation.getQuantity());
      reservation.markConsumed();
    });
    return true;
  }

  @Scheduled(fixedDelayString = "${app.inventory.reservation-cleanup-interval:30000}")
  @Transactional
  public void expireDueReservations() {
    Instant now = Instant.now();
    Set<UUID> productIds =
        reservationRepository.findExpiredProductIds(InventoryReservationStatus.ACTIVE, now);
    if (!productIds.isEmpty()) {
      expireForProducts(productIds, now);
    }
  }

  private Map<UUID, Integer> normalizeLines(List<InventoryReservationLine> lines) {
    if (lines == null || lines.isEmpty()) {
      throw new InvalidInventoryRequestException("At least one inventory line is required.");
    }
    Map<UUID, Integer> quantities = new TreeMap<>();
    for (InventoryReservationLine line : lines) {
      if (line == null || line.productId() == null || line.quantity() <= 0) {
        throw new InvalidInventoryRequestException(
            "Inventory lines require a product and a positive quantity.");
      }
      try {
        quantities.merge(line.productId(), line.quantity(), Math::addExact);
      } catch (ArithmeticException exception) {
        throw new InvalidInventoryRequestException("Inventory quantity is too large.");
      }
    }
    return quantities;
  }

  private Map<UUID, InventoryEntity> lockInventories(Collection<UUID> productIds) {
    List<UUID> orderedIds = new TreeSet<>(productIds).stream().toList();
    Map<UUID, InventoryEntity> inventories =
        inventoryRepository.lockAllByProductIds(orderedIds).stream()
            .collect(Collectors.toMap(InventoryEntity::getProductId, Function.identity()));
    if (inventories.size() != orderedIds.size()) {
      throw new InventoryNotFoundException();
    }
    return inventories;
  }

  private void expireForProducts(Collection<UUID> productIds, Instant now) {
    if (productIds.isEmpty()) {
      return;
    }
    Set<UUID> expiredProductIds =
        reservationRepository.findExpiredProductIdsForProducts(
            InventoryReservationStatus.ACTIVE, now, productIds);
    if (expiredProductIds.isEmpty()) {
      return;
    }

    Map<UUID, InventoryEntity> inventories = lockInventories(expiredProductIds);
    Map<UUID, Integer> availableBefore = availableQuantities(inventories);
    List<InventoryReservationEntity> expired =
        reservationRepository.lockExpiredForProducts(
            InventoryReservationStatus.ACTIVE, now, expiredProductIds);
    expired.forEach(reservation -> {
      InventoryEntity inventory = inventories.get(reservation.getProductId());
      if (inventory == null) {
        throw new IllegalStateException("Reserved inventory row is missing.");
      }
      inventory.releaseReservation(reservation.getQuantity());
      reservation.markExpired();
    });
    publishAvailabilityTransitions(inventories, availableBefore);
  }

  private Map<UUID, Integer> availableQuantities(Map<UUID, InventoryEntity> inventories) {
    Map<UUID, Integer> available = new HashMap<>();
    inventories.forEach(
        (productId, inventory) -> available.put(productId, inventory.getAvailableQuantity()));
    return available;
  }

  private void publishAvailabilityTransitions(
      Map<UUID, InventoryEntity> inventories, Map<UUID, Integer> availableBefore) {
    inventories.forEach((productId, inventory) -> {
      if (availableBefore.getOrDefault(productId, 0) == 0 && inventory.getAvailableQuantity() > 0) {
        eventPublisher.publishEvent(new InventoryStockAvailableEvent(productId));
      }
    });
  }
}
