package com.example.shoppingcart.inventory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest
class InventoryReservationIntegrationTest {
  @Autowired private JdbcTemplate jdbcTemplate;
  @Autowired private InventoryReservationService reservationService;

  @Test
  void concurrentReservationsCannotOversellTheLastUnit() throws Exception {
    UUID productId = insertProduct(1);
    ExecutorService executor = Executors.newFixedThreadPool(2);
    CountDownLatch ready = new CountDownLatch(2);
    CountDownLatch start = new CountDownLatch(1);

    try {
      Future<Boolean> first = executor.submit(() -> attemptReservation(productId, ready, start));
      Future<Boolean> second = executor.submit(() -> attemptReservation(productId, ready, start));
      assertTrue(ready.await(5, TimeUnit.SECONDS));
      start.countDown();

      assertEquals(
          1,
          (first.get(10, TimeUnit.SECONDS) ? 1 : 0) + (second.get(10, TimeUnit.SECONDS) ? 1 : 0));
      assertEquals(1, quantity(productId, "quantity_on_hand"));
      assertEquals(1, quantity(productId, "quantity_reserved"));
      assertEquals(
          1,
          jdbcTemplate.queryForObject(
              "SELECT COUNT(*) FROM inventory_reservations "
                  + "WHERE product_id = ? AND status = 'ACTIVE'",
              Integer.class,
              productId));
    } finally {
      start.countDown();
      executor.shutdownNow();
      jdbcTemplate.update("DELETE FROM products WHERE id = ?", productId);
    }
  }

  @Test
  void multiProductReservationRollsBackWhenAnyLineLacksStock() {
    UUID availableProduct = insertProduct(2);
    UUID emptyProduct = insertProduct(0);
    try {
      assertThrows(
          InsufficientStockException.class,
          () ->
              reservationService.reserve(
                  List.of(
                      new InventoryReservationLine(availableProduct, 1),
                      new InventoryReservationLine(emptyProduct, 1))));

      assertEquals(0, quantity(availableProduct, "quantity_reserved"));
      assertEquals(0, quantity(emptyProduct, "quantity_reserved"));
      assertEquals(
          0,
          jdbcTemplate.queryForObject(
              "SELECT COUNT(*) FROM inventory_reservations WHERE product_id IN (?, ?)",
              Integer.class,
              availableProduct,
              emptyProduct));
    } finally {
      jdbcTemplate.update(
          "DELETE FROM products WHERE id IN (?, ?)", availableProduct, emptyProduct);
    }
  }

  @Test
  void releaseAndExpiryRestoreAvailableStockAndConsumptionReducesOnHand() {
    UUID productId = insertProduct(5);
    try {
      InventoryReservationReceipt expiring =
          reservationService.reserve(List.of(new InventoryReservationLine(productId, 2)));
      jdbcTemplate.update(
          "UPDATE inventory_reservations SET expires_at = ? WHERE reservation_id = ?",
          Timestamp.from(Instant.now().minusSeconds(1)),
          expiring.reservationId());
      reservationService.expireDueReservations();

      assertEquals(0, quantity(productId, "quantity_reserved"));
      assertEquals(
          "EXPIRED",
          jdbcTemplate.queryForObject(
              "SELECT status FROM inventory_reservations WHERE reservation_id = ?",
              String.class,
              expiring.reservationId()));

      InventoryReservationReceipt failedPayment =
          reservationService.reserve(List.of(new InventoryReservationLine(productId, 2)));
      reservationService.release(failedPayment.reservationId());
      assertEquals(0, quantity(productId, "quantity_reserved"));

      InventoryReservationReceipt paid =
          reservationService.reserve(List.of(new InventoryReservationLine(productId, 2)));
      assertTrue(reservationService.consume(paid.reservationId()));
      assertEquals(3, quantity(productId, "quantity_on_hand"));
      assertEquals(0, quantity(productId, "quantity_reserved"));
      assertTrue(reservationService.consume(paid.reservationId()));
    } finally {
      jdbcTemplate.update("DELETE FROM products WHERE id = ?", productId);
    }
  }

  private boolean attemptReservation(UUID productId, CountDownLatch ready, CountDownLatch start)
      throws InterruptedException {
    ready.countDown();
    if (!start.await(5, TimeUnit.SECONDS)) {
      throw new IllegalStateException("Reservation test did not start.");
    }
    try {
      reservationService.reserve(List.of(new InventoryReservationLine(productId, 1)));
      return true;
    } catch (InsufficientStockException exception) {
      return false;
    }
  }

  private UUID insertProduct(int quantityOnHand) {
    UUID productId = UUID.randomUUID();
    String suffix = UUID.randomUUID().toString().replace("-", "");
    jdbcTemplate.update(
        "INSERT INTO products "
            + "(id, sku, slug, name, price, currency, status, created_at, updated_at) "
            + "VALUES (?, ?, ?, ?, 1.00, 'USD', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
        productId,
        "INV-" + suffix,
        "inventory-test-" + suffix,
        "Inventory Concurrency Test Product");
    jdbcTemplate.update(
        "INSERT INTO inventory (product_id, quantity_on_hand, quantity_reserved, version, updated_at) "
            + "VALUES (?, ?, 0, 0, CURRENT_TIMESTAMP)",
        productId,
        quantityOnHand);
    return productId;
  }

  private int quantity(UUID productId, String column) {
    return jdbcTemplate.queryForObject(
        "SELECT " + column + " FROM inventory WHERE product_id = ?", Integer.class, productId);
  }
}
