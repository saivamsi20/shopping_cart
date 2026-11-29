package com.example.shoppingcart.orders.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.shoppingcart.identity.UserPrincipal;
import com.example.shoppingcart.notifications.NotificationDelivery;
import com.example.shoppingcart.notifications.NotificationEmail;
import com.example.shoppingcart.notifications.NotificationEmailContentService;
import com.example.shoppingcart.notifications.NotificationOutboxRepository;
import com.example.shoppingcart.orders.OrderStatus;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
class OrderApiIntegrationTest {
  @Autowired private MockMvc mockMvc;
  @Autowired private JdbcTemplate jdbcTemplate;
  @Autowired private PasswordEncoder passwordEncoder;
  @Autowired private NotificationEmailContentService notificationEmailContentService;
  @Autowired private NotificationOutboxRepository notificationOutboxRepository;

  @Test
  @Transactional
  void customerCanReadOnlyTheirOwnOrderHistoryAndDetails() throws Exception {
    UUID ownerId = insertUser();
    UUID otherUserId = insertUser();
    TestOrder order = insertOrder(ownerId, OrderStatus.CONFIRMED);
    NotificationEmail confirmationEmail =
        notificationEmailContentService
            .create(
                new NotificationDelivery(UUID.randomUUID(), "ORDER_CONFIRMED", "ORDER", order.id()))
            .orElseThrow();
    assertEquals(emailFor(ownerId), confirmationEmail.recipient());
    assertTrue(confirmationEmail.body().contains("1 × Order History Product"));
    assertTrue(confirmationEmail.body().contains("18.50 USD"));

    MvcResult list =
        mockMvc
            .perform(get("/api/orders").with(user(principal(ownerId, "CUSTOMER"))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(1))
            .andExpect(jsonPath("$.content[0].orderStatus").value("CONFIRMED"))
            .andExpect(jsonPath("$.content[0].paymentStatus").value("CAPTURED"))
            .andReturn();
    org.junit.jupiter.api.Assertions.assertNotNull(list.getResponse().getContentAsString());

    mockMvc
        .perform(
            get("/api/orders/{orderId}", order.id()).with(user(principal(ownerId, "CUSTOMER"))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.orderId").value(order.id().toString()))
        .andExpect(jsonPath("$.items[0].productName").value("Order History Product"))
        .andExpect(jsonPath("$.statusHistory[0].fromStatus").doesNotExist())
        .andExpect(jsonPath("$.statusHistory[0].toStatus").value("CONFIRMED"))
        .andExpect(jsonPath("$.statusHistory[0].changedAt").isNotEmpty());

    mockMvc
        .perform(
            get("/api/orders/{orderId}", order.id()).with(user(principal(otherUserId, "CUSTOMER"))))
        .andExpect(status().isNotFound());
    mockMvc.perform(get("/api/orders")).andExpect(status().isUnauthorized());
  }

  @Test
  @Transactional
  void adminsCanAdvanceOrderFulfillmentAndStatusChangesAreRecorded() throws Exception {
    UUID ownerId = insertUser();
    UUID adminId = insertUser();
    TestOrder order = insertOrder(ownerId, OrderStatus.CONFIRMED);

    mockMvc.perform(get("/api/admin/orders")).andExpect(status().isUnauthorized());
    mockMvc
        .perform(get("/api/admin/orders").with(user(principal(ownerId, "CUSTOMER"))))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(
            get("/api/admin/orders")
                .param("status", "CONFIRMED")
                .with(user(principal(adminId, "ADMIN"))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content[0].orderId").value(order.id().toString()));

    mockMvc
        .perform(
            put("/api/admin/orders/{orderId}/status", order.id())
                .with(user(principal(adminId, "ADMIN")))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"PROCESSING\"}"))
        .andExpect(status().isForbidden());

    mockMvc
        .perform(updateStatus(adminId, order.id(), "PROCESSING"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.orderStatus").value("PROCESSING"))
        .andExpect(jsonPath("$.statusHistory[1].changeSource").value("ADMIN"))
        .andExpect(jsonPath("$.statusHistory[1].changedAt").isNotEmpty());
    mockMvc
        .perform(updateStatus(adminId, order.id(), "SHIPPED"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.orderStatus").value("SHIPPED"))
        .andExpect(jsonPath("$.statusHistory.length()").value(3));
    mockMvc
        .perform(updateStatus(adminId, order.id(), "DELIVERED"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.orderStatus").value("DELIVERED"))
        .andExpect(jsonPath("$.statusHistory.length()").value(4));

    assertEquals(1, countOutbox(order.id(), "ORDER_SHIPPED"));
    assertEquals(0, countOutbox(order.id(), "ORDER_CONFIRMED"));
    var shippedEvent =
        notificationOutboxRepository
            .findAllByAggregateTypeAndAggregateIdOrderByCreatedAtAsc("ORDER", order.id())
            .stream()
            .filter(event -> event.getEventType().equals("ORDER_SHIPPED"))
            .findFirst()
            .orElseThrow();
    NotificationEmail shippedEmail =
        notificationEmailContentService
            .create(
                new NotificationDelivery(
                    shippedEvent.getId(),
                    shippedEvent.getEventType(),
                    shippedEvent.getAggregateType(),
                    shippedEvent.getAggregateId()))
            .orElseThrow();
    assertEquals(emailFor(ownerId), shippedEmail.recipient());
    assertTrue(shippedEmail.subject().contains("has shipped"));
    assertTrue(shippedEmail.body().contains(order.id().toString()));
  }

  @Test
  @Transactional
  void adminCannotSkipFulfillmentStatesOrUseUnboundedPagination() throws Exception {
    UUID ownerId = insertUser();
    UUID adminId = insertUser();
    TestOrder order = insertOrder(ownerId, OrderStatus.CONFIRMED);

    mockMvc.perform(updateStatus(adminId, order.id(), "SHIPPED")).andExpect(status().isConflict());
  }

  @Test
  @Transactional
  void orderPaginationRejectsUnboundedPageSizes() throws Exception {
    UUID adminId = insertUser();
    mockMvc
        .perform(
            get("/api/admin/orders").param("size", "101").with(user(principal(adminId, "ADMIN"))))
        .andExpect(status().isBadRequest());
  }

  private org.springframework.test.web.servlet.RequestBuilder updateStatus(
      UUID adminId, UUID orderId, String status) {
    return put("/api/admin/orders/{orderId}/status", orderId)
        .with(user(principal(adminId, "ADMIN")))
        .with(csrf())
        .contentType(MediaType.APPLICATION_JSON)
        .content("{\"status\":\"" + status + "\"}");
  }

  private UUID insertUser() {
    UUID id = UUID.randomUUID();
    String email = emailFor(id);
    jdbcTemplate.update(
        "insert into app_users (id, email, normalized_email, password_hash, full_name, enabled, created_at, updated_at)"
            + " values (?, ?, ?, ?, ?, true, now(), now())",
        id,
        email,
        email,
        passwordEncoder.encode("test-only-order-password"),
        "Order Test User");
    return id;
  }

  private String emailFor(UUID id) {
    return id.toString().replace("-", "") + "@example.test";
  }

  private TestOrder insertOrder(UUID ownerId, OrderStatus orderStatus) {
    UUID orderId = UUID.randomUUID();
    String idempotencyKey = "order-fixture-" + orderId;
    String paymentStatus = orderStatus == OrderStatus.PAYMENT_FAILED ? "FAILED" : "CAPTURED";
    jdbcTemplate.update(
        "insert into orders (id, user_id, status, idempotency_key, currency, subtotal, shipping_amount, total_amount,"
            + " shipping_recipient, shipping_address_line1, shipping_city, shipping_region, shipping_postal_code,"
            + " shipping_country_code, created_at, updated_at, checkout_fingerprint)"
            + " values (?, ?, ?, ?, 'USD', 18.50, 0.00, 18.50, 'Order Test User', '1 Test Road',"
            + " 'Test City', 'Test Region', '12345', 'US', now(), now(), ?)",
        orderId,
        ownerId,
        orderStatus.name(),
        idempotencyKey,
        "a".repeat(64));
    jdbcTemplate.update(
        "insert into payment_records (id, order_id, provider, provider_reference, status, idempotency_key, amount, currency, created_at, updated_at)"
            + " values (?, ?, 'LOCAL_MOCK', ?, ?, ?, 18.50, 'USD', now(), now())",
        UUID.randomUUID(),
        orderId,
        "fixture-payment-" + orderId,
        paymentStatus,
        orderId.toString());
    jdbcTemplate.update(
        "insert into order_items (id, order_id, product_name, sku, quantity, unit_price, line_total, created_at, updated_at)"
            + " values (?, ?, 'Order History Product', 'ORDER-FIXTURE', 1, 18.50, 18.50, now(), now())",
        UUID.randomUUID(),
        orderId);
    jdbcTemplate.update(
        "insert into order_status_history (id, order_id, from_status, to_status, changed_by_user_id, change_source, created_at, updated_at)"
            + " values (?, ?, null, ?, null, 'SYSTEM', now(), now())",
        UUID.randomUUID(),
        orderId,
        orderStatus.name());
    return new TestOrder(orderId);
  }

  private int countOutbox(UUID orderId, String eventType) {
    return jdbcTemplate.queryForObject(
        "select count(*) from notification_outbox where aggregate_type = 'ORDER' and aggregate_id = ? and event_type = ?",
        Integer.class,
        orderId,
        eventType);
  }

  private UserPrincipal principal(UUID id, String role) {
    String email = id.toString().replace("-", "") + "@example.test";
    return new UserPrincipal(
        id,
        email,
        email,
        "Order Test User",
        passwordEncoder.encode("test-only-order-password"),
        true,
        List.of(role));
  }

  private record TestOrder(UUID id) {}
}
