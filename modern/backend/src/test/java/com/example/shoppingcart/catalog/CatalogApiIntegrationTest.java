package com.example.shoppingcart.catalog;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
class CatalogApiIntegrationTest {
  @Autowired private MockMvc mockMvc;

  @Test
  @Transactional
  void publicCatalogFiltersByCategoryAndAttributesSortsAndPaginates() throws Exception {
    String suffix = UUID.randomUUID().toString().replace("-", "");
    String categorySlug = "catalog-" + suffix;
    String categoryId = createCategory(categorySlug);
    String higherPriceSlug = "red-speaker-" + suffix;
    String lowerPriceSlug = "red-headphones-" + suffix;
    createProduct(
        "SKU-A-" + suffix,
        higherPriceSlug,
        "Wireless Speaker",
        "Acme",
        30,
        "ACTIVE",
        categoryId,
        "red");
    createProduct(
        "SKU-B-" + suffix,
        lowerPriceSlug,
        "Wireless Headphones",
        "Acme",
        10,
        "ACTIVE",
        categoryId,
        "red");
    createProduct(
        "SKU-C-" + suffix,
        "blue-lamp-" + suffix,
        "Blue Lamp",
        "Acme",
        20,
        "ACTIVE",
        categoryId,
        "blue");
    createProduct(
        "SKU-D-" + suffix,
        "draft-speaker-" + suffix,
        "Draft Speaker",
        "Acme",
        5,
        "DRAFT",
        categoryId,
        "red");

    MvcResult firstPage =
        mockMvc
            .perform(
                get("/api/catalog/products")
                    .param("category", categorySlug)
                    .param("attribute", "COLOR=red")
                    .param("sort", "price")
                    .param("direction", "asc")
                    .param("page", "0")
                    .param("size", "1"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(2))
            .andExpect(jsonPath("$.totalPages").value(2))
            .andExpect(jsonPath("$.hasNext").value(true))
            .andExpect(jsonPath("$.content[0].slug").value(lowerPriceSlug))
            .andReturn();
    org.junit.jupiter.api.Assertions.assertNotNull(firstPage.getResponse().getContentAsString());

    mockMvc
        .perform(
            get("/api/catalog/products")
                .param("category", categorySlug)
                .param("attribute", "color=red")
                .param("sort", "price")
                .param("direction", "asc")
                .param("page", "1")
                .param("size", "1"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content[0].slug").value(higherPriceSlug));
  }

  @Test
  @Transactional
  void productDetailAndAdminArchiveAreConsistent() throws Exception {
    String suffix = UUID.randomUUID().toString().replace("-", "");
    String slug = "catalog-detail-" + suffix;
    String categoryId = createCategory("detail-" + suffix);
    String productId =
        createProduct(
            "SKU-" + suffix, slug, "Detailed Product", "Demo", 42, "ACTIVE", categoryId, "silver");

    mockMvc
        .perform(get("/api/catalog/products/" + slug))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.name").value("Detailed Product"))
        .andExpect(jsonPath("$.category.slug").value("detail-" + suffix))
        .andExpect(jsonPath("$.attributes[0].name").value("color"))
        .andExpect(jsonPath("$.attributes[0].value").value("silver"));

    mockMvc
        .perform(
            post("/api/admin/products/{productId}/archive", productId)
                .with(user("admin").roles("ADMIN"))
                .with(csrf()))
        .andExpect(status().isNoContent());

    mockMvc.perform(get("/api/catalog/products/" + slug)).andExpect(status().isNotFound());
  }

  @Test
  @Transactional
  void adminCatalogRequiresAdminRoleAndSupportsProductUpdates() throws Exception {
    mockMvc.perform(get("/api/admin/products")).andExpect(status().isUnauthorized());
    mockMvc
        .perform(get("/api/admin/products").with(user("customer").roles("CUSTOMER")))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(
            post("/api/admin/categories")
                .with(user("customer").roles("CUSTOMER"))
                .with(csrf())
                .contentType("application/json")
                .content(categoryJson("denied-" + UUID.randomUUID(), "Denied")))
        .andExpect(status().isForbidden());

    String suffix = UUID.randomUUID().toString().replace("-", "");
    String categoryId = createCategory("update-" + suffix);
    String productId =
        createProduct(
            "SKU-" + suffix,
            "update-product-" + suffix,
            "Original Name",
            "Demo",
            12,
            "ACTIVE",
            categoryId,
            "black");

    mockMvc
        .perform(
            put("/api/admin/products/{productId}", productId)
                .with(user("admin").roles("ADMIN"))
                .with(csrf())
                .contentType("application/json")
                .content(
                    productJson(
                        "SKU-" + suffix,
                        "update-product-" + suffix,
                        "Updated Name",
                        "Demo",
                        15,
                        "ACTIVE",
                        categoryId,
                        "black")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.name").value("Updated Name"))
        .andExpect(jsonPath("$.price").value(15));
  }

  @Test
  @Transactional
  void invalidPageAndSortRequestsReturnBadRequest() throws Exception {
    mockMvc
        .perform(get("/api/catalog/products").param("size", "101"))
        .andExpect(status().isBadRequest());
    mockMvc
        .perform(get("/api/catalog/products").param("sort", "passwordHash"))
        .andExpect(status().isBadRequest());
  }

  private String createCategory(String slug) throws Exception {
    MvcResult result =
        mockMvc
            .perform(
                post("/api/admin/categories")
                    .with(user("admin").roles("ADMIN"))
                    .with(csrf())
                    .contentType("application/json")
                    .content(categoryJson(slug, "Test Category")))
            .andExpect(status().isCreated())
            .andReturn();
    return JsonPath.read(result.getResponse().getContentAsString(), "$.id");
  }

  private String createProduct(
      String sku,
      String slug,
      String name,
      String brand,
      int price,
      String status,
      String categoryId,
      String color)
      throws Exception {
    MvcResult result =
        mockMvc
            .perform(
                post("/api/admin/products")
                    .with(user("admin").roles("ADMIN"))
                    .with(csrf())
                    .contentType("application/json")
                    .content(productJson(sku, slug, name, brand, price, status, categoryId, color)))
            .andExpect(status().isCreated())
            .andReturn();
    return JsonPath.read(result.getResponse().getContentAsString(), "$.id");
  }

  private String categoryJson(String slug, String name) {
    return "{\"slug\":\"" + slug + "\",\"name\":\"" + name + "\",\"active\":true}";
  }

  private String productJson(
      String sku,
      String slug,
      String name,
      String brand,
      int price,
      String status,
      String categoryId,
      String color) {
    return "{\"sku\":\""
        + sku
        + "\",\"slug\":\""
        + slug
        + "\",\"name\":\""
        + name
        + "\",\"description\":\"Test description\",\"brand\":\""
        + brand
        + "\",\"price\":"
        + price
        + ",\"currency\":\"USD\",\"status\":\""
        + status
        + "\",\"categoryId\":\""
        + categoryId
        + "\",\"attributes\":[{\"name\":\"COLOR\",\"value\":\""
        + color
        + "\"}]}";
  }
}
