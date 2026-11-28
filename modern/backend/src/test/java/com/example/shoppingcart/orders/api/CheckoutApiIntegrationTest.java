package com.example.shoppingcart.orders.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.shoppingcart.identity.UserPrincipal;
import com.example.shoppingcart.orders.payment.PaymentCommand;
import com.example.shoppingcart.orders.payment.PaymentOutcome;
import com.example.shoppingcart.orders.payment.PaymentProvider;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Import(CheckoutApiIntegrationTest.TestPaymentConfiguration.class)
class CheckoutApiIntegrationTest {
  private static final String SHIPPING_ADDRESS =
      "{\"shippingAddress\":{\"recipient\":\"Checkout Test\","
          + "\"addressLine1\":\"12 Main Street\",\"addressLine2\":\"\","
          + "\"city\":\"Test City\",\"region\":\"Test Region\","
          + "\"postalCode\":\"12345\",\"countryCode\":\"us\"}}";

  @Autowired private MockMvc mockMvc;
  @Autowired private JdbcTemplate jdbcTemplate;
  @Autowired private PasswordEncoder passwordEncoder;
  @Autowired private ControlledPaymentProvider paymentProvider;
  @PersistenceContext private EntityManager entityManager;

  @BeforeEach
  void resetPaymentProvider() {
    paymentProvider.setApproved(true);
    paymentProvider.resetCallCount();
  }

  @Test
  @Transactional
  void successfulCheckoutSnapshotsServerPricesConsumesStockAndReplaysIdempotently()
      throws Exception {
    UUID userId = insertUser();
    TestProduct product = insertProduct(5, "12.50");
    insertCart(userId, product.id(), 2);

    MvcResult first =
        mockMvc
            .perform(checkout(userId, "success-key-001", SHIPPING_ADDRESS))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.orderStatus").value("CONFIRMED"))
            .andExpect(jsonPath("$.paymentStatus").value("CAPTURED"))
            .andExpect(jsonPath("$.subtotal").value(25.0))
            .andExpect(jsonPath("$.shippingAmount").value(0.0))
            .andExpect(jsonPath("$.totalAmount").value(25.0))
            .andExpect(jsonPath("$.currency").value("USD"))
            .andExpect(jsonPath("$.items[0].productName").value("Checkout Test Product"))
            .andExpect(jsonPath("$.items[0].unitPrice").value(12.5))
            .andExpect(jsonPath("$.items[0].quantity").value(2))
            .andReturn();
    String orderId =
        com.jayway.jsonpath.JsonPath.read(first.getResponse().getContentAsString(), "$.orderId");

    mockMvc
        .perform(checkout(userId, "success-key-001", SHIPPING_ADDRESS))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.orderId").value(orderId))
        .andExpect(jsonPath("$.orderStatus").value("CONFIRMED"));

    assertEquals(1, paymentProvider.callCount());
    assertEquals(3, inventoryQuantity(product.id(), "quantity_on_hand"));
    assertEquals(0, inventoryQuantity(product.id(), "quantity_reserved"));
    assertEquals(1, countOrders(userId));
    assertEquals(1, countPayments(userId));
    assertEquals(1, countOutbox(UUID.fromString(orderId), "ORDER_CONFIRMED"));
    mockMvc
        .perform(get("/api/cart").with(user(principal(userId))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items.length()").value(0));
  }

  @Test
  @Transactional
  void failedPaymentReleasesStockKeepsCartAndRequiresNewKeyForRetry() throws Exception {
    UUID userId = insertUser();
    TestProduct product = insertProduct(4, "8.00");
    insertCart(userId, product.id(), 2);
    paymentProvider.setApproved(false);

    MvcResult failed =
        mockMvc
            .perform(checkout(userId, "failed-key-001", SHIPPING_ADDRESS))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.orderStatus").value("PAYMENT_FAILED"))
            .andExpect(jsonPath("$.paymentStatus").value("FAILED"))
            .andReturn();
    String failedOrderId =
        com.jayway.jsonpath.JsonPath.read(failed.getResponse().getContentAsString(), "$.orderId");

    assertEquals(4, inventoryQuantity(product.id(), "quantity_on_hand"));
    assertEquals(0, inventoryQuantity(product.id(), "quantity_reserved"));
    mockMvc
        .perform(get("/api/cart").with(user(principal(userId))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items.length()").value(1));

    paymentProvider.setApproved(true);
    mockMvc
        .perform(checkout(userId, "failed-key-001", SHIPPING_ADDRESS))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.orderId").value(failedOrderId))
        .andExpect(jsonPath("$.orderStatus").value("PAYMENT_FAILED"));
    assertEquals(1, paymentProvider.callCount());

    mockMvc
        .perform(checkout(userId, "retry-key-002", SHIPPING_ADDRESS))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.orderStatus").value("CONFIRMED"))
        .andExpect(jsonPath("$.paymentStatus").value("CAPTURED"));

    assertEquals(2, paymentProvider.callCount());
    assertEquals(2, inventoryQuantity(product.id(), "quantity_on_hand"));
    assertEquals(0, inventoryQuantity(product.id(), "quantity_reserved"));
    assertEquals(2, countOrders(userId));
  }

  @Test
  @Transactional
  void insufficientStockCreatesNoOrderAndDoesNotCallPaymentProvider() throws Exception {
    UUID userId = insertUser();
    TestProduct product = insertProduct(1, "9.00");
    insertCart(userId, product.id(), 2);

    mockMvc
        .perform(checkout(userId, "stock-key-001", SHIPPING_ADDRESS))
        .andExpect(status().isConflict());

    assertEquals(0, countOrders(userId));
    assertEquals(0, countPayments(userId));
    assertEquals(0, paymentProvider.callCount());
    assertEquals(1, inventoryQuantity(product.id(), "quantity_on_hand"));
    assertEquals(0, inventoryQuantity(product.id(), "quantity_reserved"));
  }

  @Test
  @Transactional
  void idempotencyKeyCannotBeReusedForDifferentShippingAddress() throws Exception {
    UUID userId = insertUser();
    TestProduct product = insertProduct(2, "5.00");
    insertCart(userId, product.id(), 1);
    mockMvc
        .perform(checkout(userId, "address-key-001", SHIPPING_ADDRESS))
        .andExpect(status().isOk());

    String changedAddress = SHIPPING_ADDRESS.replace("12 Main Street", "99 Other Street");
    mockMvc
        .perform(checkout(userId, "address-key-001", changedAddress))
        .andExpect(status().isConflict());

    assertEquals(1, paymentProvider.callCount());
    assertEquals(1, countOrders(userId));
  }

  @Test
  void checkoutRequiresAuthenticationAndCsrf() throws Exception {
    mockMvc
        .perform(
            post("/api/checkout")
                .with(csrf())
                .header("Idempotency-Key", "auth-key-001")
                .contentType(MediaType.APPLICATION_JSON)
                .content(SHIPPING_ADDRESS))
        .andExpect(status().isUnauthorized());

    mockMvc
        .perform(
            post("/api/checkout")
                .with(user(principal(UUID.randomUUID())))
                .header("Idempotency-Key", "csrf-key-001")
                .contentType(MediaType.APPLICATION_JSON)
                .content(SHIPPING_ADDRESS))
        .andExpect(status().isForbidden());
  }

  private RequestBuilder checkout(UUID userId, String key, String body) {
    return post("/api/checkout")
        .with(user(principal(userId)))
        .with(csrf())
        .header("Idempotency-Key", key)
        .contentType(MediaType.APPLICATION_JSON)
        .content(body);
  }

  private UUID insertUser() {
    UUID id = UUID.randomUUID();
    String email = id.toString().replace("-", "") + "@example.test";
    jdbcTemplate.update(
        "insert into app_users (id, email, normalized_email, password_hash, full_name, enabled, created_at, updated_at)"
            + " values (?, ?, ?, ?, ?, true, now(), now())",
        id,
        email,
        email,
        passwordEncoder.encode("test-only-checkout-password"),
        "Checkout Test User");
    return id;
  }

  private TestProduct insertProduct(int quantityOnHand, String price) {
    UUID id = UUID.randomUUID();
    String suffix = id.toString().replace("-", "");
    jdbcTemplate.update(
        "insert into products (id, sku, slug, name, brand, price, currency, status, created_at, updated_at)"
            + " values (?, ?, ?, ?, ?, ?, 'USD', 'ACTIVE', now(), now())",
        id,
        "CHECKOUT-" + suffix,
        "checkout-product-" + suffix,
        "Checkout Test Product",
        "Checkout Test Brand",
        new BigDecimal(price));
    jdbcTemplate.update(
        "insert into inventory (product_id, quantity_on_hand, quantity_reserved, version, updated_at)"
            + " values (?, ?, 0, 0, now())",
        id,
        quantityOnHand);
    return new TestProduct(id);
  }

  private void insertCart(UUID userId, UUID productId, int quantity) {
    UUID cartId = UUID.randomUUID();
    jdbcTemplate.update(
        "insert into carts (id, user_id, status, created_at, updated_at)"
            + " values (?, ?, 'ACTIVE', now(), now())",
        cartId,
        userId);
    jdbcTemplate.update(
        "insert into cart_items (id, cart_id, product_id, quantity, created_at, updated_at)"
            + " values (?, ?, ?, ?, now(), now())",
        UUID.randomUUID(),
        cartId,
        productId,
        quantity);
  }

  private int inventoryQuantity(UUID productId, String column) {
    entityManager.flush();
    return jdbcTemplate.queryForObject(
        "select " + column + " from inventory where product_id = ?", Integer.class, productId);
  }

  private int countOrders(UUID userId) {
    return jdbcTemplate.queryForObject(
        "select count(*) from orders where user_id = ?", Integer.class, userId);
  }

  private int countPayments(UUID userId) {
    return jdbcTemplate.queryForObject(
        "select count(*) from payment_records p join orders o on o.id = p.order_id where o.user_id = ?",
        Integer.class,
        userId);
  }

  private int countOutbox(UUID orderId, String eventType) {
    return jdbcTemplate.queryForObject(
        "select count(*) from notification_outbox where aggregate_type = 'ORDER' and aggregate_id = ? and event_type = ?",
        Integer.class,
        orderId,
        eventType);
  }

  private UserPrincipal principal(UUID id) {
    String email = id.toString().replace("-", "") + "@example.test";
    return new UserPrincipal(
        id,
        email,
        email,
        "Checkout Test User",
        passwordEncoder.encode("test-only-checkout-password"),
        true,
        List.of("CUSTOMER"));
  }

  private record TestProduct(UUID id) {}

  @TestConfiguration
  static class TestPaymentConfiguration {
    @Bean
    @Primary
    ControlledPaymentProvider controlledPaymentProvider() {
      return new ControlledPaymentProvider();
    }
  }

  static class ControlledPaymentProvider implements PaymentProvider {
    private final AtomicReference<Boolean> approved = new AtomicReference<>(true);
    private final AtomicInteger calls = new AtomicInteger();

    @Override
    public String providerCode() {
      return "TEST_MOCK";
    }

    @Override
    public PaymentOutcome process(PaymentCommand command) {
      calls.incrementAndGet();
      return new PaymentOutcome(approved.get(), "test-payment-" + command.orderId());
    }

    void setApproved(boolean value) {
      approved.set(value);
    }

    int callCount() {
      return calls.get();
    }

    void resetCallCount() {
      calls.set(0);
    }
  }
}
