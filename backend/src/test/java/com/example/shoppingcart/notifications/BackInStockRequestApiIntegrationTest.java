package com.example.shoppingcart.notifications;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.shoppingcart.identity.UserPrincipal;
import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class BackInStockRequestApiIntegrationTest {
  @Autowired private JdbcTemplate jdbcTemplate;
  @Autowired private MockMvc mockMvc;

  private UUID productId;
  private UUID firstUserId;
  private UUID secondUserId;

  @AfterEach
  void cleanUp() {
    if (productId != null) {
      jdbcTemplate.update(
          "DELETE FROM notification_outbox WHERE aggregate_id IN "
              + "(SELECT id FROM back_in_stock_requests WHERE product_id = ?)",
          productId);
      jdbcTemplate.update("DELETE FROM back_in_stock_requests WHERE product_id = ?", productId);
      jdbcTemplate.update("DELETE FROM inventory WHERE product_id = ?", productId);
      jdbcTemplate.update("DELETE FROM products WHERE id = ?", productId);
    }
    deleteUser(firstUserId);
    deleteUser(secondUserId);
  }

  @Test
  void requestRequiresLoginAndCsrfAndIsIdempotentForTheSignedInAccount() throws Exception {
    productId = insertProduct(0);
    firstUserId = insertUser("back-in-stock-" + UUID.randomUUID() + "@example.test");
    secondUserId = insertUser("back-in-stock-other-" + UUID.randomUUID() + "@example.test");
    String requestBody = "{\"productId\":\"" + productId + "\"}";

    mockMvc
        .perform(
            post("/api/back-in-stock-requests")
                .with(csrf())
                .contentType("application/json")
                .content(requestBody))
        .andExpect(status().isUnauthorized());

    mockMvc
        .perform(
            post("/api/back-in-stock-requests")
                .with(user(principal(firstUserId)))
                .contentType("application/json")
                .content(requestBody))
        .andExpect(status().isForbidden());

    MvcResult created =
        mockMvc
            .perform(
                post("/api/back-in-stock-requests")
                    .with(user(principal(firstUserId)))
                    .with(csrf())
                    .contentType("application/json")
                    .content(requestBody))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("ACTIVE"))
            .andReturn();
    String requestId = JsonPath.read(created.getResponse().getContentAsString(), "$.requestId");

    MvcResult duplicate =
        mockMvc
            .perform(
                post("/api/back-in-stock-requests")
                    .with(user(principal(firstUserId)))
                    .with(csrf())
                    .contentType("application/json")
                    .content(requestBody))
            .andExpect(status().isOk())
            .andReturn();
    assertEquals(
        requestId, JsonPath.read(duplicate.getResponse().getContentAsString(), "$.requestId"));

    mockMvc
        .perform(
            get("/api/back-in-stock-requests/{requestId}", requestId)
                .with(user(principal(firstUserId))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.productId").value(productId.toString()));

    mockMvc
        .perform(
            get("/api/back-in-stock-requests/{requestId}", requestId)
                .with(user(principal(secondUserId))))
        .andExpect(status().isNotFound());

    mockMvc
        .perform(
            delete("/api/back-in-stock-requests/{requestId}", requestId)
                .with(user(principal(firstUserId)))
                .with(csrf()))
        .andExpect(status().isNoContent());

    mockMvc
        .perform(
            get("/api/back-in-stock-requests/{requestId}", requestId)
                .with(user(principal(firstUserId))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("CANCELLED"));
  }

  @Test
  void cannotRegisterAnAlertForAnInStockProduct() throws Exception {
    productId = insertProduct(1);
    firstUserId = insertUser("in-stock-" + UUID.randomUUID() + "@example.test");

    mockMvc
        .perform(
            post("/api/back-in-stock-requests")
                .with(user(principal(firstUserId)))
                .with(csrf())
                .contentType("application/json")
                .content("{\"productId\":\"" + productId + "\"}"))
        .andExpect(status().isConflict());

    assertEquals(
        0,
        jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM back_in_stock_requests WHERE product_id = ?",
            Integer.class,
            productId));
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
        "Back In Stock Test User");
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
        "BACK-IN-STOCK-" + suffix,
        "back-in-stock-test-" + suffix,
        "Back In Stock Test Product");
    jdbcTemplate.update(
        "INSERT INTO inventory (product_id, quantity_on_hand, quantity_reserved, version, updated_at) "
            + "VALUES (?, ?, 0, 0, CURRENT_TIMESTAMP)",
        id,
        onHand);
    return id;
  }

  private UserPrincipal principal(UUID userId) {
    String email =
        jdbcTemplate.queryForObject(
            "SELECT email FROM app_users WHERE id = ?", String.class, userId);
    return new UserPrincipal(
        userId,
        email,
        email.toLowerCase(),
        "Test Customer",
        "unused",
        true,
        java.util.List.of("CUSTOMER"));
  }

  private void deleteUser(UUID userId) {
    if (userId != null) {
      jdbcTemplate.update("DELETE FROM notification_outbox WHERE aggregate_id = ?", userId);
      jdbcTemplate.update("DELETE FROM app_users WHERE id = ?", userId);
    }
  }
}
