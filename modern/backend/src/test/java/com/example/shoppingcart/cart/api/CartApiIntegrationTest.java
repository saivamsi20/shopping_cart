package com.example.shoppingcart.cart.api;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.shoppingcart.identity.UserPrincipal;
import com.example.shoppingcart.inventory.InventoryService;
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
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
class CartApiIntegrationTest {
  @Autowired private MockMvc mockMvc;
  @Autowired private JdbcTemplate jdbcTemplate;
  @Autowired private InventoryService inventoryService;
  @Autowired private PasswordEncoder passwordEncoder;

  @Test
  void cartRequiresAuthenticationAndStateChangesRequireCsrf() throws Exception {
    mockMvc.perform(get("/api/cart")).andExpect(status().isUnauthorized());

    UUID userId = UUID.randomUUID();
    mockMvc
        .perform(
            post("/api/cart/items")
                .with(user(principal(userId)))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"productId\":\"" + UUID.randomUUID() + "\",\"quantity\":1}"))
        .andExpect(status().isForbidden());
  }

  @Test
  @Transactional
  void customerCanBuildRetrieveUpdateAndRemovePersistentCartItems() throws Exception {
    UUID userId = insertUser();
    TestProduct product = insertProduct(5, "12.50");

    String cartId =
        mockMvc
            .perform(addItem(userId, product.id(), 2))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items.length()").value(1))
            .andExpect(jsonPath("$.items[0].quantity").value(2))
            .andExpect(jsonPath("$.items[0].unitPrice").value(12.5))
            .andExpect(jsonPath("$.items[0].lineTotal").value(25.0))
            .andExpect(jsonPath("$.items[0].availableQuantity").value(5))
            .andExpect(jsonPath("$.items[0].stockSufficient").value(true))
            .andReturn()
            .getResponse()
            .getContentAsString();
    String id = com.jayway.jsonpath.JsonPath.read(cartId, "$.id");

    mockMvc
        .perform(get("/api/cart").with(user(principal(userId))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(id))
        .andExpect(jsonPath("$.items[0].productId").value(product.id().toString()));

    mockMvc
        .perform(
            put("/api/cart/items/{productId}", product.id())
                .with(user(principal(userId)))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"quantity\":3}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items[0].quantity").value(3))
        .andExpect(jsonPath("$.items[0].lineTotal").value(37.5));

    mockMvc
        .perform(
            delete("/api/cart/items/{productId}", product.id())
                .with(user(principal(userId)))
                .with(csrf()))
        .andExpect(status().isNoContent());
    mockMvc
        .perform(get("/api/cart").with(user(principal(userId))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(id))
        .andExpect(jsonPath("$.items.length()").value(0));
  }

  @Test
  @Transactional
  void cartIsPrivateToTheSignedInCustomer() throws Exception {
    UUID ownerId = insertUser();
    UUID otherUserId = insertUser();
    TestProduct product = insertProduct(5, "8.00");
    mockMvc.perform(addItem(ownerId, product.id(), 1)).andExpect(status().isOk());

    mockMvc
        .perform(get("/api/cart").with(user(principal(otherUserId))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items.length()").value(0));
  }

  @Test
  @Transactional
  void addRejectsQuantityAboveAvailableStockWithoutCreatingCart() throws Exception {
    UUID userId = insertUser();
    TestProduct product = insertProduct(2, "8.00");

    mockMvc
        .perform(addItem(userId, product.id(), 3))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.availableQuantity").value(2));
  }

  @Test
  @Transactional
  void cartDisplaysCurrentStockAndUpdateRejectsNowUnavailableQuantity() throws Exception {
    UUID userId = insertUser();
    TestProduct product = insertProduct(4, "8.00");
    mockMvc.perform(addItem(userId, product.id(), 3)).andExpect(status().isOk());
    inventoryService.setQuantityOnHand(product.id(), 2);

    mockMvc
        .perform(get("/api/cart").with(user(principal(userId))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items[0].availableQuantity").value(2))
        .andExpect(jsonPath("$.items[0].stockSufficient").value(false));

    mockMvc
        .perform(
            put("/api/cart/items/{productId}", product.id())
                .with(user(principal(userId)))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"quantity\":3}"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.availableQuantity").value(2));
  }

  @Test
  @Transactional
  void addRejectsUnknownOrInactiveProductsAndInvalidQuantities() throws Exception {
    UUID userId = insertUser();
    TestProduct inactive = insertProduct(4, "8.00", "DRAFT");

    mockMvc.perform(addItem(userId, inactive.id(), 1)).andExpect(status().isConflict());

    TestProduct active = insertProduct(4, "8.00");
    mockMvc.perform(addItem(userId, active.id(), 0)).andExpect(status().isBadRequest());
    mockMvc.perform(addItem(userId, UUID.randomUUID(), 1)).andExpect(status().isNotFound());
  }

  private org.springframework.test.web.servlet.RequestBuilder addItem(
      UUID userId, UUID productId, int quantity) throws Exception {
    return post("/api/cart/items")
        .with(user(principal(userId)))
        .with(csrf())
        .contentType(MediaType.APPLICATION_JSON)
        .content("{\"productId\":\"" + productId + "\",\"quantity\":" + quantity + "}");
  }

  private UUID insertUser() {
    UUID id = UUID.randomUUID();
    String suffix = id.toString().replace("-", "");
    String email = suffix + "@example.test";
    jdbcTemplate.update(
        "insert into app_users (id, email, normalized_email, password_hash, full_name, enabled, created_at, updated_at)"
            + " values (?, ?, ?, ?, ?, true, now(), now())",
        id,
        email,
        email,
        passwordEncoder.encode("test-only-cart-password"),
        "Cart Test User");
    return id;
  }

  private TestProduct insertProduct(int quantityOnHand, String price) {
    return insertProduct(quantityOnHand, price, "ACTIVE");
  }

  private TestProduct insertProduct(int quantityOnHand, String price, String status) {
    UUID id = UUID.randomUUID();
    String suffix = id.toString().replace("-", "");
    jdbcTemplate.update(
        "insert into products (id, sku, slug, name, brand, price, currency, status, created_at, updated_at)"
            + " values (?, ?, ?, ?, ?, ?, 'USD', ?, now(), now())",
        id,
        "CART-" + suffix,
        "cart-product-" + suffix,
        "Cart Test Product",
        "Test Brand",
        new java.math.BigDecimal(price),
        status);
    jdbcTemplate.update(
        "insert into inventory (product_id, quantity_on_hand, quantity_reserved, version, updated_at)"
            + " values (?, ?, 0, 0, now())",
        id,
        quantityOnHand);
    return new TestProduct(id);
  }

  private UserPrincipal principal(UUID id) {
    String email = id.toString().replace("-", "") + "@example.test";
    return new UserPrincipal(
        id,
        email,
        email,
        "Cart Test User",
        passwordEncoder.encode("test-only-cart-password"),
        true,
        List.of("CUSTOMER"));
  }

  private record TestProduct(UUID id) {}
}
