package com.example.shoppingcart.catalog.api;

import com.example.shoppingcart.catalog.CatalogImageService;
import com.example.shoppingcart.catalog.CatalogImageService.ImageContent;
import com.example.shoppingcart.catalog.CatalogService;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/catalog")
public class CatalogController {
  private final CatalogService catalogService;
  private final CatalogImageService imageService;

  public CatalogController(CatalogService catalogService, CatalogImageService imageService) {
    this.catalogService = catalogService;
    this.imageService = imageService;
  }

  @GetMapping("/categories")
  public List<CategorySummaryResponse> categories() {
    return catalogService.publicCategories();
  }

  @GetMapping("/products")
  public PageResponse<ProductSummaryResponse> products(
      @RequestParam(required = false) String q,
      @RequestParam(required = false) String category,
      @RequestParam(required = false) String brand,
      @RequestParam(required = false) BigDecimal minPrice,
      @RequestParam(required = false) BigDecimal maxPrice,
      @RequestParam(required = false, name = "attribute") List<String> attributes,
      @RequestParam(defaultValue = "name") String sort,
      @RequestParam(defaultValue = "asc") String direction,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "24") int size) {
    return catalogService.browseProducts(
        q, category, brand, minPrice, maxPrice, attributes, sort, direction, page, size);
  }

  @GetMapping("/products/{slug}")
  public ProductDetailResponse product(@PathVariable String slug) {
    return catalogService.getProduct(slug);
  }

  @GetMapping("/images/{imageId}")
  public ResponseEntity<byte[]> image(@PathVariable UUID imageId) {
    ImageContent image = imageService.readPublic(imageId);
    return ResponseEntity.ok()
        .contentType(MediaType.parseMediaType(image.contentType()))
        .cacheControl(CacheControl.maxAge(java.time.Duration.ofHours(1)).cachePublic())
        .header("X-Content-Type-Options", "nosniff")
        .body(image.bytes());
  }
}
