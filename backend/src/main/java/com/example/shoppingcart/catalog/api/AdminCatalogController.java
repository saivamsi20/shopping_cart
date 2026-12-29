package com.example.shoppingcart.catalog.api;

import com.example.shoppingcart.catalog.CatalogImageService;
import com.example.shoppingcart.catalog.CatalogService;
import com.example.shoppingcart.catalog.ProductStatus;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/admin")
public class AdminCatalogController {
  private final CatalogService catalogService;
  private final CatalogImageService imageService;

  public AdminCatalogController(CatalogService catalogService, CatalogImageService imageService) {
    this.catalogService = catalogService;
    this.imageService = imageService;
  }

  @GetMapping("/products")
  public PageResponse<AdminProductResponse> products(
      @RequestParam(required = false) String q,
      @RequestParam(required = false) String category,
      @RequestParam(required = false) String brand,
      @RequestParam(required = false) BigDecimal minPrice,
      @RequestParam(required = false) BigDecimal maxPrice,
      @RequestParam(required = false, name = "attribute") List<String> attributes,
      @RequestParam(required = false) ProductStatus status,
      @RequestParam(defaultValue = "name") String sort,
      @RequestParam(defaultValue = "asc") String direction,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "24") int size) {
    return catalogService.adminProducts(
        q, category, brand, minPrice, maxPrice, attributes, status, sort, direction, page, size);
  }

  @GetMapping("/products/{productId}")
  public AdminProductResponse product(@PathVariable UUID productId) {
    return catalogService.getAdminProduct(productId);
  }

  @PostMapping("/products")
  public ResponseEntity<AdminProductResponse> createProduct(
      @Valid @org.springframework.web.bind.annotation.RequestBody ProductUpsertRequest request) {
    AdminProductResponse product = catalogService.createProduct(request);
    return ResponseEntity.created(URI.create("/api/admin/products/" + product.id())).body(product);
  }

  @PutMapping("/products/{productId}")
  public AdminProductResponse updateProduct(
      @PathVariable UUID productId,
      @Valid @org.springframework.web.bind.annotation.RequestBody ProductUpsertRequest request) {
    return catalogService.updateProduct(productId, request);
  }

  @PostMapping("/products/{productId}/archive")
  public ResponseEntity<Void> archiveProduct(@PathVariable UUID productId) {
    catalogService.archiveProduct(productId);
    return ResponseEntity.noContent().build();
  }

  @PostMapping(
      value = "/products/{productId}/images",
      consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ResponseEntity<ProductImageResponse> uploadImage(
      @PathVariable UUID productId,
      @RequestPart("file") MultipartFile file,
      @RequestParam String altText,
      @RequestParam(defaultValue = "0") int displayOrder) {
    ProductImageResponse image = imageService.upload(productId, file, altText, displayOrder);
    return ResponseEntity.created(URI.create(image.url())).body(image);
  }

  @DeleteMapping("/products/{productId}/images/{imageId}")
  public ResponseEntity<Void> deleteImage(
      @PathVariable UUID productId, @PathVariable UUID imageId) {
    imageService.delete(productId, imageId);
    return ResponseEntity.noContent().build();
  }

  @GetMapping("/categories")
  public List<CategoryResponse> categories() {
    return catalogService.adminCategories();
  }

  @PostMapping("/categories")
  public ResponseEntity<CategoryResponse> createCategory(
      @Valid @org.springframework.web.bind.annotation.RequestBody CategoryUpsertRequest request) {
    CategoryResponse category = catalogService.createCategory(request);
    return ResponseEntity.created(URI.create("/api/admin/categories/" + category.id()))
        .body(category);
  }

  @PutMapping("/categories/{categoryId}")
  public CategoryResponse updateCategory(
      @PathVariable UUID categoryId,
      @Valid @org.springframework.web.bind.annotation.RequestBody CategoryUpsertRequest request) {
    return catalogService.updateCategory(categoryId, request);
  }

  @PostMapping("/categories/{categoryId}/archive")
  public ResponseEntity<Void> archiveCategory(@PathVariable UUID categoryId) {
    catalogService.archiveCategory(categoryId);
    return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
  }
}
