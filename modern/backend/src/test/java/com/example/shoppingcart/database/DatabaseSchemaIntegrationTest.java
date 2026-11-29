package com.example.shoppingcart.database;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
class DatabaseSchemaIntegrationTest {
  private static final Set<String> CORE_TABLES =
      Set.of(
          "roles",
          "app_users",
          "user_roles",
          "categories",
          "products",
          "product_attributes",
          "product_images",
          "inventory",
          "inventory_reservations",
          "carts",
          "cart_items",
          "orders",
          "order_items",
          "payment_records",
          "payment_webhook_events",
          "back_in_stock_requests",
          "notification_outbox");

  @Autowired private JdbcTemplate jdbcTemplate;

  @Test
  void flywayCreatesCoreTablesAndSeedRoles() {
    List<String> tableNames =
        jdbcTemplate.queryForList(
            "SELECT table_name FROM information_schema.tables WHERE table_schema = current_schema()",
            String.class);

    assertTrue(tableNames.containsAll(CORE_TABLES));
    assertEquals(2, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM roles", Integer.class));
    assertEquals(
        1,
        jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM flyway_schema_history WHERE version = '3' AND success",
            Integer.class));
    List<String> catalogIndexes =
        jdbcTemplate.queryForList(
            "SELECT indexname FROM pg_indexes WHERE schemaname = current_schema()", String.class);
    assertTrue(
        catalogIndexes.containsAll(
            List.of(
                "products_status_name_idx",
                "products_status_price_idx",
                "products_status_created_idx",
                "inventory_reservations_expiry_idx",
                "notification_outbox_pending_delivery_idx",
                "notification_outbox_processing_claim_idx",
                "notification_outbox_failed_created_idx",
                "notification_outbox_event_aggregate_uidx",
                "payment_records_expiry_idx",
                "payment_records_razorpay_link_uq",
                "payment_records_razorpay_payment_uq",
                "payment_webhook_events_received_idx")));
    assertEquals(
        1,
        jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM flyway_schema_history WHERE version = '6' AND success",
            Integer.class));
    assertEquals(
        1,
        jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM flyway_schema_history WHERE version = '7' AND success",
            Integer.class));
    assertEquals(
        1,
        jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM flyway_schema_history WHERE version = '8' AND success",
            Integer.class));
    String changeSourceCheck =
        jdbcTemplate.queryForObject(
            "SELECT check_clause FROM information_schema.check_constraints "
                + "WHERE constraint_name = 'order_status_history_change_source_check'",
            String.class);
    assertTrue(changeSourceCheck.contains("PAYMENT_PROVIDER"));
  }

  @Test
  @Transactional
  void normalizedEmailMustBeUnique() {
    UUID firstId = UUID.randomUUID();
    UUID duplicateId = UUID.randomUUID();
    insertUser(firstId, "first@example.test", "same@example.test");

    assertThrows(
        DataIntegrityViolationException.class,
        () -> insertUser(duplicateId, "second@example.test", "same@example.test"));
  }

  @Test
  @Transactional
  void inventoryCannotReserveMoreThanAvailable() {
    UUID productId = insertProduct("INV-" + UUID.randomUUID());

    assertThrows(
        DataIntegrityViolationException.class,
        () ->
            jdbcTemplate.update(
                "INSERT INTO inventory (product_id, quantity_on_hand, quantity_reserved, version, updated_at) "
                    + "VALUES (?, 2, 3, 0, CURRENT_TIMESTAMP)",
                productId));
  }

  @Test
  @Transactional
  void userCannotHaveTwoActiveCarts() {
    UUID userId = UUID.randomUUID();
    insertUser(userId, "cart@example.test", "cart@example.test");
    insertCart(UUID.randomUUID(), userId);

    assertThrows(
        DataIntegrityViolationException.class, () -> insertCart(UUID.randomUUID(), userId));
  }

  private void insertUser(UUID id, String email, String normalizedEmail) {
    jdbcTemplate.update(
        "INSERT INTO app_users "
            + "(id, email, normalized_email, password_hash, full_name, enabled, created_at, updated_at) "
            + "VALUES (?, ?, ?, ?, ?, TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
        id,
        email,
        normalizedEmail,
        "test-only-password-hash",
        "Integration Test User");
  }

  private UUID insertProduct(String sku) {
    UUID id = UUID.randomUUID();
    jdbcTemplate.update(
        "INSERT INTO products "
            + "(id, sku, slug, name, price, currency, status, created_at, updated_at) "
            + "VALUES (?, ?, ?, ?, 1.00, 'USD', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
        id,
        sku,
        "test-" + id,
        "Integration Test Product");
    return id;
  }

  private void insertCart(UUID id, UUID userId) {
    jdbcTemplate.update(
        "INSERT INTO carts (id, user_id, status, created_at, updated_at) "
            + "VALUES (?, ?, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
        id,
        userId);
  }
}
