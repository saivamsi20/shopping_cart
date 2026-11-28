package com.example.shoppingcart.inventory.api;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.shoppingcart.inventory.InventoryReservationLine;
import com.example.shoppingcart.inventory.InventoryReservationService;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
class InventoryApiIntegrationTest {
  @Autowired private MockMvc mockMvc;
  @Autowired private JdbcTemplate jdbcTemplate;
  @Autowired private InventoryReservationService reservationService;

  @Test
  @Transactional
  void adminCanUpdateInventoryAndCatalogReportsAvailability() throws Exception {
    TestProduct product = insertProduct(0);

    mockMvc
        .perform(get("/api/admin/products/{productId}/inventory", product.productId()))
        .andExpect(status().isUnauthorized());
    mockMvc
        .perform(
            put("/api/admin/products/{productId}/inventory", product.productId())
                .with(user("customer").roles("CUSTOMER"))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"quantityOnHand\":4}"))
        .andExpect(status().isForbidden());

    mockMvc
        .perform(
            put("/api/admin/products/{productId}/inventory", product.productId())
                .with(user("admin").roles("ADMIN"))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"quantityOnHand\":4}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.quantityOnHand").value(4))
        .andExpect(jsonPath("$.quantityReserved").value(0))
        .andExpect(jsonPath("$.availableQuantity").value(4));
    mockMvc
        .perform(get("/api/catalog/products/{slug}", product.slug()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.inStock").value(true));

    mockMvc
        .perform(
            put("/api/admin/products/{productId}/inventory", product.productId())
                .with(user("admin").roles("ADMIN"))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"quantityOnHand\":0}"))
        .andExpect(status().isOk());
    mockMvc
        .perform(get("/api/catalog/products/{slug}", product.slug()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.inStock").value(false));
  }

  @Test
  @Transactional
  void inventoryCannotBeReducedBelowAnActiveReservation() throws Exception {
    TestProduct product = insertProduct(5);
    reservationService.reserve(List.of(new InventoryReservationLine(product.productId(), 3)));

    mockMvc
        .perform(
            put("/api/admin/products/{productId}/inventory", product.productId())
                .with(user("admin").roles("ADMIN"))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"quantityOnHand\":2}"))
        .andExpect(status().isConflict());

    mockMvc
        .perform(
            get("/api/admin/products/{productId}/inventory", product.productId())
                .with(user("admin").roles("ADMIN")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.quantityOnHand").value(5))
        .andExpect(jsonPath("$.quantityReserved").value(3));
  }

  @Test
  @Transactional
  void negativeStockQuantityIsRejected() throws Exception {
    TestProduct product = insertProduct(0);

    mockMvc
        .perform(
            put("/api/admin/products/{productId}/inventory", product.productId())
                .with(user("admin").roles("ADMIN"))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"quantityOnHand\":-1}"))
        .andExpect(status().isBadRequest());
  }

  private TestProduct insertProduct(int quantityOnHand) {
    UUID categoryId = UUID.randomUUID();
    UUID productId = UUID.randomUUID();
    String suffix = UUID.randomUUID().toString().replace("-", "");
    String slug = "inventory-product-" + suffix;
    jdbcTemplate.update(
        "INSERT INTO categories (id, slug, name, active, created_at, updated_at) "
            + "VALUES (?, ?, ?, TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
        categoryId,
        "inventory-category-" + suffix,
        "Inventory Test Category");
    jdbcTemplate.update(
        "INSERT INTO products "
            + "(id, category_id, sku, slug, name, price, currency, status, created_at, updated_at) "
            + "VALUES (?, ?, ?, ?, ?, 1.00, 'USD', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
        productId,
        categoryId,
        "INV-" + suffix,
        slug,
        "Inventory Test Product");
    jdbcTemplate.update(
        "INSERT INTO inventory (product_id, quantity_on_hand, quantity_reserved, version, updated_at) "
            + "VALUES (?, ?, 0, 0, CURRENT_TIMESTAMP)",
        productId,
        quantityOnHand);
    return new TestProduct(productId, slug);
  }

  private record TestProduct(UUID productId, String slug) {}
}
