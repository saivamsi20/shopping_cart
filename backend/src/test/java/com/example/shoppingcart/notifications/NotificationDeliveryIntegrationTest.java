package com.example.shoppingcart.notifications;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.shoppingcart.identity.UserAccountService;
import com.example.shoppingcart.identity.UserRepository;
import com.example.shoppingcart.identity.api.RegisterRequest;
import com.example.shoppingcart.inventory.InventoryService;
import com.jayway.jsonpath.JsonPath;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest(properties = "app.notifications.outbox.max-attempts=2")
@AutoConfigureMockMvc
class NotificationDeliveryIntegrationTest {
  @Autowired private JdbcTemplate jdbcTemplate;
  @Autowired private BackInStockRequestService backInStockRequestService;
  @Autowired private InventoryService inventoryService;
  @Autowired private NotificationOutboxRepository outboxRepository;
  @Autowired private NotificationOutboxCompletionService completionService;
  @Autowired private NotificationEmailContentService contentService;
  @Autowired private UserAccountService userAccountService;
  @Autowired private UserRepository userRepository;
  @Autowired private MockMvc mockMvc;

  private final List<UUID> userIds = new ArrayList<>();
  private final List<UUID> productIds = new ArrayList<>();
  private final List<UUID> requestIds = new ArrayList<>();
  private final RecordingEmailSender emailSender = new RecordingEmailSender();

  @AfterEach
  void cleanUp() {
    for (UUID requestId : requestIds) {
      jdbcTemplate.update("DELETE FROM notification_outbox WHERE aggregate_id = ?", requestId);
    }
    for (UUID productId : productIds) {
      jdbcTemplate.update(
          "DELETE FROM notification_outbox WHERE aggregate_id IN "
              + "(SELECT id FROM back_in_stock_requests WHERE product_id = ?)",
          productId);
      jdbcTemplate.update("DELETE FROM back_in_stock_requests WHERE product_id = ?", productId);
      jdbcTemplate.update("DELETE FROM inventory WHERE product_id = ?", productId);
      jdbcTemplate.update("DELETE FROM products WHERE id = ?", productId);
    }
    for (UUID userId : userIds) {
      jdbcTemplate.update("DELETE FROM notification_outbox WHERE aggregate_id = ?", userId);
      jdbcTemplate.update("DELETE FROM app_users WHERE id = ?", userId);
    }
    userIds.clear();
    productIds.clear();
    requestIds.clear();
  }

  @Test
  void stockReturnQueuesAndDeliversOneEmailThenMarksTheRequestNotified() {
    String email = "stock-alert-" + UUID.randomUUID() + "@example.test";
    UUID userId = insertUser(email);
    UUID productId = insertProduct(0);
    BackInStockRegistrationResult registration =
        backInStockRequestService.register(userId, productId);
    requestIds.add(registration.requestId());

    inventoryService.setQuantityOnHand(productId, 3);

    NotificationOutboxEntity queued = findEvent("BACK_IN_STOCK", registration.requestId());
    assertEquals(NotificationOutboxStatus.PENDING, queued.getStatus());
    NotificationDelivery delivery = beginDelivery(queued);
    NotificationEmail emailMessage = contentService.create(delivery).orElseThrow();
    emailSender.send(emailMessage);
    completionService.delivered(queued.getId());

    NotificationOutboxEntity delivered = outboxRepository.findById(queued.getId()).orElseThrow();
    assertEquals(NotificationOutboxStatus.DELIVERED, delivered.getStatus());
    assertEquals(1, delivered.getAttemptCount());
    assertEquals(
        BackInStockStatus.NOTIFIED,
        jdbcTemplate.queryForObject(
            "SELECT status FROM back_in_stock_requests WHERE id = ?",
            BackInStockStatus.class,
            registration.requestId()));
    assertEquals(1, emailSender.sent().size());
    assertEquals(email, emailSender.sent().getFirst().recipient());
    assertTrue(emailSender.sent().getFirst().body().contains("Back In Stock Test Product"));

    inventoryService.setQuantityOnHand(productId, 4);
    assertEquals(
        1,
        outboxRepository
            .findAllByAggregateTypeAndAggregateIdOrderByCreatedAtAsc(
                "BACK_IN_STOCK_REQUEST", registration.requestId())
            .size());
    assertEquals(1, emailSender.sent().size());
  }

  @Test
  void accountRegistrationEmailUsesTheProfileAddress() {
    String email = "new-account-" + UUID.randomUUID() + "@example.test";
    var account =
        userAccountService.register(
            new RegisterRequest(email, "safe-test-password", "New Customer"));
    UUID userId = userRepository.findByNormalizedEmail(email.toLowerCase()).orElseThrow().getId();
    userIds.add(userId);

    NotificationOutboxEntity queued = findEvent("ACCOUNT_REGISTERED", userId);
    assertEquals(NotificationOutboxStatus.PENDING, queued.getStatus());
    NotificationDelivery delivery = beginDelivery(queued);
    NotificationEmail emailMessage = contentService.create(delivery).orElseThrow();
    emailSender.send(emailMessage);
    completionService.delivered(queued.getId());

    assertEquals(email, emailSender.sent().getFirst().recipient());
    assertEquals(
        NotificationOutboxStatus.DELIVERED,
        outboxRepository.findById(queued.getId()).orElseThrow().getStatus());
    assertFalse(account.email().isBlank());
  }

  @Test
  void failedEmailRetriesAndAppearsInAdminReportWithoutRecipientOrPayload() throws Exception {
    String email = "failure-" + UUID.randomUUID() + "@example.test";
    userAccountService.register(
        new RegisterRequest(email, "safe-test-password", "Failure Customer"));
    UUID userId = userRepository.findByNormalizedEmail(email.toLowerCase()).orElseThrow().getId();
    userIds.add(userId);
    NotificationOutboxEntity queued = findEvent("ACCOUNT_REGISTERED", userId);
    emailSender.setFail(true);

    NotificationDelivery delivery = beginDelivery(queued);
    NotificationEmail emailMessage = contentService.create(delivery).orElseThrow();
    IllegalStateException firstFailure =
        assertThrows(IllegalStateException.class, () -> emailSender.send(emailMessage));
    completionService.deliveryFailed(queued.getId(), firstFailure.getClass().getSimpleName());
    NotificationOutboxEntity retry = outboxRepository.findById(queued.getId()).orElseThrow();
    assertEquals(NotificationOutboxStatus.PENDING, retry.getStatus());
    assertEquals(1, retry.getAttemptCount());
    assertEquals("IllegalStateException", retry.getLastError());

    jdbcTemplate.update(
        "UPDATE notification_outbox SET next_attempt_at = CURRENT_TIMESTAMP WHERE id = ?",
        queued.getId());
    NotificationDelivery retryDelivery =
        beginDelivery(outboxRepository.findById(queued.getId()).orElseThrow());
    IllegalStateException secondFailure =
        assertThrows(
            IllegalStateException.class,
            () -> emailSender.send(contentService.create(retryDelivery).orElseThrow()));
    completionService.deliveryFailed(queued.getId(), secondFailure.getClass().getSimpleName());
    NotificationOutboxEntity failed = outboxRepository.findById(queued.getId()).orElseThrow();
    assertEquals(NotificationOutboxStatus.FAILED, failed.getStatus());
    assertEquals(2, failed.getAttemptCount());

    MvcResult result =
        mockMvc
            .perform(get("/api/admin/notifications/failed").with(user("admin").roles("ADMIN")))
            .andExpect(status().isOk())
            .andReturn();
    List<Map<String, Object>> items =
        JsonPath.read(result.getResponse().getContentAsString(), "$.items");
    Map<String, Object> reported =
        items.stream()
            .filter(item -> queued.getId().toString().equals(item.get("id")))
            .findFirst()
            .orElseThrow();
    assertEquals("IllegalStateException", reported.get("errorCode"));
    assertFalse(reported.containsKey("recipient"));
    assertFalse(reported.containsKey("payload"));

    mockMvc
        .perform(get("/api/admin/notifications/failed").with(user("customer").roles("CUSTOMER")))
        .andExpect(status().isForbidden());
  }

  private NotificationOutboxEntity findEvent(String eventType, UUID aggregateId) {
    return outboxRepository
        .findAllByAggregateTypeAndAggregateIdOrderByCreatedAtAsc(
            eventType.equals("BACK_IN_STOCK") ? "BACK_IN_STOCK_REQUEST" : "USER", aggregateId)
        .stream()
        .filter(event -> event.getEventType().equals(eventType))
        .findFirst()
        .orElseThrow();
  }

  private NotificationDelivery beginDelivery(NotificationOutboxEntity queued) {
    queued.markProcessing(Instant.now());
    NotificationOutboxEntity processing = outboxRepository.saveAndFlush(queued);
    return new NotificationDelivery(
        processing.getId(),
        processing.getEventType(),
        processing.getAggregateType(),
        processing.getAggregateId());
  }

  private UUID insertUser(String email) {
    UUID userId = UUID.randomUUID();
    jdbcTemplate.update(
        "INSERT INTO app_users "
            + "(id, email, normalized_email, password_hash, full_name, enabled, created_at, updated_at) "
            + "VALUES (?, ?, ?, ?, ?, TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
        userId,
        email,
        email.toLowerCase(),
        "test-only-password-hash",
        "Stock Alert Customer");
    userIds.add(userId);
    return userId;
  }

  private UUID insertProduct(int onHand) {
    UUID id = UUID.randomUUID();
    String suffix = UUID.randomUUID().toString().replace("-", "");
    jdbcTemplate.update(
        "INSERT INTO products "
            + "(id, sku, slug, name, price, currency, status, created_at, updated_at) "
            + "VALUES (?, ?, ?, ?, 12.00, 'USD', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
        id,
        "NOTIFY-" + suffix,
        "notification-test-" + suffix,
        "Back In Stock Test Product");
    jdbcTemplate.update(
        "INSERT INTO inventory (product_id, quantity_on_hand, quantity_reserved, version, updated_at) "
            + "VALUES (?, ?, 0, 0, CURRENT_TIMESTAMP)",
        id,
        onHand);
    productIds.add(id);
    return id;
  }

  static class RecordingEmailSender implements NotificationEmailSender {
    private final List<NotificationEmail> sent = new ArrayList<>();
    private boolean fail;

    @Override
    public void send(NotificationEmail email) {
      if (fail) {
        throw new IllegalStateException("Sensitive recipient value: " + email.recipient());
      }
      sent.add(email);
    }

    List<NotificationEmail> sent() {
      return List.copyOf(sent);
    }

    void setFail(boolean shouldFail) {
      fail = shouldFail;
    }
  }
}
