package com.example.shoppingcart.catalog;

import com.example.shoppingcart.catalog.ProductSpecifications.AttributeFilter;
import com.example.shoppingcart.catalog.api.AdminProductResponse;
import com.example.shoppingcart.catalog.api.CategoryResponse;
import com.example.shoppingcart.catalog.api.CategorySummaryResponse;
import com.example.shoppingcart.catalog.api.CategoryUpsertRequest;
import com.example.shoppingcart.catalog.api.PageResponse;
import com.example.shoppingcart.catalog.api.ProductAttributeRequest;
import com.example.shoppingcart.catalog.api.ProductAttributeResponse;
import com.example.shoppingcart.catalog.api.ProductDetailResponse;
import com.example.shoppingcart.catalog.api.ProductImageResponse;
import com.example.shoppingcart.catalog.api.ProductSummaryResponse;
import com.example.shoppingcart.catalog.api.ProductUpsertRequest;
import com.example.shoppingcart.inventory.InventoryService;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CatalogService {
  private static final int MAX_PAGE_SIZE = 100;
  private static final int MAX_ATTRIBUTE_FILTERS = 10;

  private final ProductRepository productRepository;
  private final CategoryRepository categoryRepository;
  private final ProductAttributeRepository attributeRepository;
  private final ProductImageRepository imageRepository;
  private final InventoryService inventoryService;

  public CatalogService(
      ProductRepository productRepository,
      CategoryRepository categoryRepository,
      ProductAttributeRepository attributeRepository,
      ProductImageRepository imageRepository,
      InventoryService inventoryService) {
    this.productRepository = productRepository;
    this.categoryRepository = categoryRepository;
    this.attributeRepository = attributeRepository;
    this.imageRepository = imageRepository;
    this.inventoryService = inventoryService;
  }

  @Transactional(readOnly = true)
  public PageResponse<ProductSummaryResponse> browseProducts(
      String query,
      String categorySlug,
      String brand,
      BigDecimal minimumPrice,
      BigDecimal maximumPrice,
      List<String> rawAttributes,
      String sort,
      String direction,
      int page,
      int size) {
    validateSearch(query, minimumPrice, maximumPrice, rawAttributes, page, size);
    List<AttributeFilter> attributes = parseAttributes(rawAttributes);
    Specification<ProductEntity> specification =
        ProductSpecifications.matching(
            true, null, query, categorySlug, brand, minimumPrice, maximumPrice, attributes);
    Page<ProductEntity> products =
        productRepository.findAll(specification, pageRequest(page, size, sort, direction));
    List<ProductEntity> rows = products.getContent();
    Map<UUID, CategoryEntity> categories = categoriesFor(rows);
    Map<UUID, List<ProductImageResponse>> images = imagesFor(rows);
    Map<UUID, Boolean> stock =
        inventoryService.inStockFor(rows.stream().map(ProductEntity::getId).toList());

    return PageResponse.from(
        products.map(product -> toSummary(product, categories, images, stock)));
  }

  @Transactional(readOnly = true)
  public ProductDetailResponse getProduct(String slug) {
    ProductEntity product =
        productRepository
            .findBySlugAndStatus(normalizeSlug(slug), ProductStatus.ACTIVE)
            .filter(this::hasPublicCategory)
            .orElseThrow(CatalogNotFoundException::new);
    UUID productId = product.getId();
    return new ProductDetailResponse(
        productId,
        product.getSlug(),
        product.getName(),
        product.getDescription(),
        product.getBrand(),
        product.getPrice(),
        product.getCurrency(),
        inventoryService.inStockFor(List.of(productId)).getOrDefault(productId, false),
        toCategorySummary(categoryFor(product)),
        attributeRepository.findAllByProduct_IdOrderByAttributeNameAsc(productId).stream()
            .map(CatalogService::toAttributeResponse)
            .toList(),
        toImages(imageRepository.findAllByProduct_IdOrderByDisplayOrderAsc(productId)));
  }

  @Transactional(readOnly = true)
  public List<CategorySummaryResponse> publicCategories() {
    return categoryRepository.findAllByActiveTrueOrderByNameAsc().stream()
        .map(CatalogService::toCategorySummary)
        .toList();
  }

  @Transactional(readOnly = true)
  public CartProductSnapshot getCartProduct(UUID productId) {
    CartProductSnapshot product = cartProducts(List.of(productId)).get(productId);
    if (product == null) {
      throw new CatalogNotFoundException();
    }
    return product;
  }

  @Transactional(readOnly = true)
  public Map<UUID, CartProductSnapshot> cartProducts(Collection<UUID> productIds) {
    if (productIds.isEmpty()) {
      return Map.of();
    }
    List<ProductEntity> products = productRepository.findAllById(Set.copyOf(productIds));
    Map<UUID, CategoryEntity> categories = categoriesFor(products);
    return products.stream()
        .collect(
            Collectors.toUnmodifiableMap(
                ProductEntity::getId,
                product -> {
                  CategoryEntity category =
                      product.getCategory() == null
                          ? null
                          : categories.get(product.getCategory().getId());
                  boolean availableForSale =
                      product.getStatus() == ProductStatus.ACTIVE
                          && (product.getCategory() == null
                              || category != null && category.isActive());
                  return new CartProductSnapshot(
                      product.getId(),
                      product.getSlug(),
                      product.getName(),
                      product.getPrice(),
                      product.getCurrency(),
                      availableForSale);
                }));
  }

  @Transactional(readOnly = true)
  public Map<UUID, CheckoutProductSnapshot> checkoutProducts(Collection<UUID> productIds) {
    if (productIds.isEmpty()) {
      return Map.of();
    }
    List<ProductEntity> products = productRepository.findAllById(Set.copyOf(productIds));
    Map<UUID, CategoryEntity> categories = categoriesFor(products);
    return products.stream()
        .collect(
            Collectors.toUnmodifiableMap(
                ProductEntity::getId,
                product -> {
                  CategoryEntity category =
                      product.getCategory() == null
                          ? null
                          : categories.get(product.getCategory().getId());
                  boolean availableForSale =
                      product.getStatus() == ProductStatus.ACTIVE
                          && (product.getCategory() == null
                              || category != null && category.isActive());
                  return new CheckoutProductSnapshot(
                      product.getId(),
                      product.getSku(),
                      product.getName(),
                      product.getPrice(),
                      product.getCurrency(),
                      availableForSale);
                }));
  }

  @Transactional(readOnly = true)
  public PageResponse<AdminProductResponse> adminProducts(
      String query,
      String categorySlug,
      String brand,
      BigDecimal minimumPrice,
      BigDecimal maximumPrice,
      List<String> rawAttributes,
      ProductStatus status,
      String sort,
      String direction,
      int page,
      int size) {
    validateSearch(query, minimumPrice, maximumPrice, rawAttributes, page, size);
    List<AttributeFilter> attributes = parseAttributes(rawAttributes);
    Page<ProductEntity> products =
        productRepository.findAll(
            ProductSpecifications.matching(
                false, status, query, categorySlug, brand, minimumPrice, maximumPrice, attributes),
            pageRequest(page, size, sort, direction));
    List<ProductEntity> rows = products.getContent();
    Map<UUID, CategoryEntity> categories = categoriesFor(rows);
    Map<UUID, List<ProductImageResponse>> images = imagesFor(rows);
    Map<UUID, List<ProductAttributeResponse>> productAttributes = attributesFor(rows);

    return PageResponse.from(
        products.map(product -> toAdminProduct(product, categories, images, productAttributes)));
  }

  @Transactional(readOnly = true)
  public AdminProductResponse getAdminProduct(UUID id) {
    ProductEntity product =
        productRepository.findById(id).orElseThrow(CatalogNotFoundException::new);
    return toAdminProduct(
        product,
        categoriesFor(List.of(product)),
        imagesFor(List.of(product)),
        attributesFor(List.of(product)));
  }

  @Transactional
  public AdminProductResponse createProduct(ProductUpsertRequest request) {
    String sku = normalizeSku(request.sku());
    String slug = normalizeSlug(request.slug());
    ensureWritableStatus(request.status());
    if (productRepository.existsBySku(sku) || productRepository.existsBySlug(slug)) {
      throw new CatalogConflictException();
    }
    List<NormalizedAttribute> attributes = normalizeAttributes(request.attributes());
    CategoryEntity category = resolveProductCategory(request.categoryId(), request.status());
    ProductEntity product =
        new ProductEntity(
            category,
            sku,
            slug,
            trim(request.name()),
            blankToNull(request.description()),
            blankToNull(request.brand()),
            request.price(),
            request.currency().trim().toUpperCase(Locale.ROOT),
            request.status());
    try {
      productRepository.saveAndFlush(product);
      inventoryService.initializeProduct(product.getId());
      saveAttributes(product, attributes);
      return toAdminProduct(
          product,
          categoriesFor(List.of(product)),
          imagesFor(List.of(product)),
          Map.of(product.getId(), toAttributeResponses(attributes)));
    } catch (DataIntegrityViolationException exception) {
      throw new CatalogConflictException();
    }
  }

  @Transactional
  public AdminProductResponse updateProduct(UUID id, ProductUpsertRequest request) {
    ProductEntity product =
        productRepository.findById(id).orElseThrow(CatalogNotFoundException::new);
    String sku = normalizeSku(request.sku());
    String slug = normalizeSlug(request.slug());
    ensureWritableStatus(request.status());
    if (productRepository.existsBySkuAndIdNot(sku, id)
        || productRepository.existsBySlugAndIdNot(slug, id)) {
      throw new CatalogConflictException();
    }
    List<NormalizedAttribute> attributes = normalizeAttributes(request.attributes());
    CategoryEntity category = resolveProductCategory(request.categoryId(), request.status());
    product.update(
        category,
        sku,
        slug,
        trim(request.name()),
        blankToNull(request.description()),
        blankToNull(request.brand()),
        request.price(),
        request.currency().trim().toUpperCase(Locale.ROOT),
        request.status());
    try {
      productRepository.saveAndFlush(product);
      attributeRepository.deleteAllByProduct_Id(id);
      attributeRepository.flush();
      saveAttributes(product, attributes);
      return toAdminProduct(
          product,
          categoriesFor(List.of(product)),
          imagesFor(List.of(product)),
          Map.of(id, toAttributeResponses(attributes)));
    } catch (DataIntegrityViolationException exception) {
      throw new CatalogConflictException();
    }
  }

  @Transactional
  public void archiveProduct(UUID id) {
    ProductEntity product =
        productRepository.findById(id).orElseThrow(CatalogNotFoundException::new);
    product.archive();
  }

  @Transactional
  public CategoryResponse createCategory(CategoryUpsertRequest request) {
    String slug = normalizeSlug(request.slug());
    if (categoryRepository.existsBySlug(slug)) {
      throw new CatalogConflictException();
    }
    CategoryEntity parent = resolveCategoryParent(request.parentId(), null);
    boolean active = request.active() == null || request.active();
    if (active && parent != null && !parent.isActive()) {
      throw new CatalogValidationException("An active category must have an active parent.");
    }
    CategoryEntity category =
        new CategoryEntity(
            slug, trim(request.name()), blankToNull(request.description()), parent, active);
    try {
      return toCategoryResponse(categoryRepository.saveAndFlush(category), parent);
    } catch (DataIntegrityViolationException exception) {
      throw new CatalogConflictException();
    }
  }

  @Transactional
  public CategoryResponse updateCategory(UUID id, CategoryUpsertRequest request) {
    CategoryEntity category =
        categoryRepository.findById(id).orElseThrow(CatalogNotFoundException::new);
    String slug = normalizeSlug(request.slug());
    if (categoryRepository.existsBySlugAndIdNot(slug, id)) {
      throw new CatalogConflictException();
    }
    CategoryEntity parent = resolveCategoryParent(request.parentId(), id);
    boolean active = request.active() == null || request.active();
    if (!active && categoryRepository.existsByParent_IdAndActiveTrue(id)) {
      throw new CatalogValidationException("Archive active child categories first.");
    }
    if (active && parent != null && !parent.isActive()) {
      throw new CatalogValidationException("An active category must have an active parent.");
    }
    category.update(slug, trim(request.name()), blankToNull(request.description()), parent, active);
    try {
      categoryRepository.flush();
      return toCategoryResponse(category, parent);
    } catch (DataIntegrityViolationException exception) {
      throw new CatalogConflictException();
    }
  }

  @Transactional
  public void archiveCategory(UUID id) {
    CategoryEntity category =
        categoryRepository.findById(id).orElseThrow(CatalogNotFoundException::new);
    if (categoryRepository.existsByParent_IdAndActiveTrue(id)) {
      throw new CatalogValidationException("Archive active child categories first.");
    }
    category.archive();
  }

  @Transactional(readOnly = true)
  public List<CategoryResponse> adminCategories() {
    List<CategoryEntity> categories = categoryRepository.findAllByOrderByNameAsc();
    Set<UUID> parentIds =
        categories.stream()
            .map(CategoryEntity::getParent)
            .filter(parent -> parent != null)
            .map(CategoryEntity::getId)
            .collect(Collectors.toSet());
    Map<UUID, CategoryEntity> parents =
        categoryRepository.findAllById(parentIds).stream()
            .collect(Collectors.toMap(CategoryEntity::getId, Function.identity()));
    return categories.stream()
        .map(category -> toCategoryResponse(category, parentFor(category, parents)))
        .toList();
  }

  private void validateSearch(
      String query,
      BigDecimal minimumPrice,
      BigDecimal maximumPrice,
      List<String> attributes,
      int page,
      int size) {
    if (query != null && query.length() > 120) {
      throw new CatalogValidationException("Search text must be 120 characters or fewer.");
    }
    if (minimumPrice != null && minimumPrice.signum() < 0) {
      throw new CatalogValidationException("Minimum price cannot be negative.");
    }
    if (maximumPrice != null && maximumPrice.signum() < 0) {
      throw new CatalogValidationException("Maximum price cannot be negative.");
    }
    if (minimumPrice != null && maximumPrice != null && minimumPrice.compareTo(maximumPrice) > 0) {
      throw new CatalogValidationException("Minimum price cannot exceed maximum price.");
    }
    if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
      throw new CatalogValidationException("Page must be non-negative and size must be 1 to 100.");
    }
    parseAttributes(attributes);
  }

  private List<AttributeFilter> parseAttributes(List<String> rawAttributes) {
    if (rawAttributes == null || rawAttributes.isEmpty()) {
      return List.of();
    }
    if (rawAttributes.size() > MAX_ATTRIBUTE_FILTERS) {
      throw new CatalogValidationException("At most 10 attribute filters may be supplied.");
    }
    return rawAttributes.stream()
        .map(raw -> {
          int separator = raw == null ? -1 : raw.indexOf('=');
          if (separator <= 0 || separator == raw.length() - 1) {
            throw new CatalogValidationException("Attribute filters must use name=value format.");
          }
          String name = raw.substring(0, separator).trim().toLowerCase(Locale.ROOT);
          String value = raw.substring(separator + 1).trim().toLowerCase(Locale.ROOT);
          if (name.isEmpty() || name.length() > 80 || value.isEmpty() || value.length() > 240) {
            throw new CatalogValidationException("Attribute filter value is invalid.");
          }
          return new AttributeFilter(name, value);
        })
        .toList();
  }

  private PageRequest pageRequest(int page, int size, String sort, String direction) {
    String sortName =
        sort == null || sort.isBlank() ? "name" : sort.trim().toLowerCase(Locale.ROOT);
    String sortDirection =
        direction == null || direction.isBlank()
            ? "asc"
            : direction.trim().toLowerCase(Locale.ROOT);
    Sort.Direction order =
        switch (sortDirection) {
          case "asc" -> Sort.Direction.ASC;
          case "desc" -> Sort.Direction.DESC;
          default -> throw new CatalogValidationException("Direction must be asc or desc.");
        };
    Sort pageSort =
        switch (sortName) {
          case "name" -> Sort.by(order, "name").and(Sort.by(Sort.Direction.ASC, "id"));
          case "price" ->
              Sort.by(order, "price")
                  .and(Sort.by(Sort.Direction.ASC, "name"))
                  .and(Sort.by(Sort.Direction.ASC, "id"));
          case "brand" ->
              Sort.by(order, "brand")
                  .and(Sort.by(Sort.Direction.ASC, "name"))
                  .and(Sort.by(Sort.Direction.ASC, "id"));
          case "newest" -> Sort.by(order, "createdAt").and(Sort.by(Sort.Direction.ASC, "id"));
          default ->
              throw new CatalogValidationException("Sort must be name, price, brand, or newest.");
        };
    return PageRequest.of(page, size, pageSort);
  }

  private CategoryEntity resolveProductCategory(UUID categoryId, ProductStatus status) {
    if (status == ProductStatus.ARCHIVED) {
      throw new CatalogValidationException("Archive a product using the archive operation.");
    }
    if (categoryId == null) {
      return null;
    }
    CategoryEntity category =
        categoryRepository.findById(categoryId).orElseThrow(CatalogNotFoundException::new);
    if (status == ProductStatus.ACTIVE && !category.isActive()) {
      throw new CatalogValidationException("An active product must belong to an active category.");
    }
    return category;
  }

  private CategoryEntity resolveCategoryParent(UUID parentId, UUID currentCategoryId) {
    if (parentId == null) {
      return null;
    }
    if (parentId.equals(currentCategoryId)) {
      throw new CatalogValidationException("A category cannot be its own parent.");
    }
    CategoryEntity parent =
        categoryRepository.findById(parentId).orElseThrow(CatalogNotFoundException::new);
    Set<UUID> visited = new HashSet<>();
    for (CategoryEntity ancestor = parent; ancestor != null; ancestor = ancestor.getParent()) {
      UUID ancestorId = ancestor.getId();
      if (!visited.add(ancestorId)) {
        throw new CatalogValidationException("The category hierarchy contains a cycle.");
      }
      if (ancestorId.equals(currentCategoryId)) {
        throw new CatalogValidationException("A category cannot be moved below its descendant.");
      }
    }
    return parent;
  }

  private void ensureWritableStatus(ProductStatus status) {
    if (status == null) {
      throw new CatalogValidationException("Product status is required.");
    }
    if (status == ProductStatus.ARCHIVED) {
      throw new CatalogValidationException("Archive a product using the archive operation.");
    }
  }

  private List<NormalizedAttribute> normalizeAttributes(List<ProductAttributeRequest> requests) {
    if (requests == null || requests.isEmpty()) {
      return List.of();
    }
    List<NormalizedAttribute> normalized =
        requests.stream()
            .map(request ->
                new NormalizedAttribute(
                    trim(request.name()).toLowerCase(Locale.ROOT), trim(request.value())))
            .sorted(Comparator.comparing(NormalizedAttribute::name))
            .toList();
    Set<String> names = new HashSet<>();
    for (NormalizedAttribute attribute : normalized) {
      if (!names.add(attribute.name())) {
        throw new CatalogValidationException("Attribute names must be unique per product.");
      }
    }
    return normalized;
  }

  private void saveAttributes(ProductEntity product, List<NormalizedAttribute> attributes) {
    if (attributes.isEmpty()) {
      return;
    }
    attributeRepository.saveAllAndFlush(
        attributes.stream()
            .map(attribute ->
                new ProductAttributeEntity(product, attribute.name(), attribute.value()))
            .toList());
  }

  private Map<UUID, CategoryEntity> categoriesFor(Collection<ProductEntity> products) {
    Set<UUID> categoryIds =
        products.stream()
            .map(ProductEntity::getCategory)
            .filter(category -> category != null)
            .map(CategoryEntity::getId)
            .collect(Collectors.toSet());
    return categoryRepository.findAllById(categoryIds).stream()
        .collect(Collectors.toMap(CategoryEntity::getId, Function.identity()));
  }

  private Map<UUID, List<ProductImageResponse>> imagesFor(Collection<ProductEntity> products) {
    Set<UUID> productIds = products.stream().map(ProductEntity::getId).collect(Collectors.toSet());
    if (productIds.isEmpty()) {
      return Map.of();
    }
    return imageRepository.findAllByProduct_IdInOrderByDisplayOrderAsc(productIds).stream()
        .collect(
            Collectors.groupingBy(
                image -> image.getProduct().getId(),
                HashMap::new,
                Collectors.mapping(CatalogService::toImageResponse, Collectors.toList())));
  }

  private Map<UUID, List<ProductAttributeResponse>> attributesFor(
      Collection<ProductEntity> products) {
    Set<UUID> productIds = products.stream().map(ProductEntity::getId).collect(Collectors.toSet());
    if (productIds.isEmpty()) {
      return Map.of();
    }
    return attributeRepository.findAllByProduct_IdInOrderByAttributeNameAsc(productIds).stream()
        .collect(
            Collectors.groupingBy(
                attribute -> attribute.getProduct().getId(),
                HashMap::new,
                Collectors.mapping(CatalogService::toAttributeResponse, Collectors.toList())));
  }

  private ProductSummaryResponse toSummary(
      ProductEntity product,
      Map<UUID, CategoryEntity> categories,
      Map<UUID, List<ProductImageResponse>> images,
      Map<UUID, Boolean> stock) {
    CategoryEntity category =
        product.getCategory() == null ? null : categories.get(product.getCategory().getId());
    return new ProductSummaryResponse(
        product.getId(),
        product.getSlug(),
        product.getName(),
        product.getBrand(),
        product.getPrice(),
        product.getCurrency(),
        stock.getOrDefault(product.getId(), false),
        toCategorySummary(category),
        images.getOrDefault(product.getId(), List.of()));
  }

  private AdminProductResponse toAdminProduct(
      ProductEntity product,
      Map<UUID, CategoryEntity> categories,
      Map<UUID, List<ProductImageResponse>> images,
      Map<UUID, List<ProductAttributeResponse>> attributes) {
    CategoryEntity category =
        product.getCategory() == null ? null : categories.get(product.getCategory().getId());
    return new AdminProductResponse(
        product.getId(),
        product.getSku(),
        product.getSlug(),
        product.getName(),
        product.getDescription(),
        product.getBrand(),
        product.getPrice(),
        product.getCurrency(),
        product.getStatus(),
        category == null ? null : category.getId(),
        attributes.getOrDefault(product.getId(), List.of()),
        images.getOrDefault(product.getId(), List.of()));
  }

  private boolean hasPublicCategory(ProductEntity product) {
    return product.getCategory() == null
        || categoryRepository
            .findById(product.getCategory().getId())
            .map(CategoryEntity::isActive)
            .orElse(false);
  }

  private CategoryEntity categoryFor(ProductEntity product) {
    if (product.getCategory() == null) {
      return null;
    }
    return categoryRepository
        .findById(product.getCategory().getId())
        .orElseThrow(CatalogNotFoundException::new);
  }

  private static CategoryEntity parentFor(
      CategoryEntity category, Map<UUID, CategoryEntity> parents) {
    return category.getParent() == null ? null : parents.get(category.getParent().getId());
  }

  private static CategorySummaryResponse toCategorySummary(CategoryEntity category) {
    return category == null
        ? null
        : new CategorySummaryResponse(category.getId(), category.getSlug(), category.getName());
  }

  private static CategoryResponse toCategoryResponse(
      CategoryEntity category, CategoryEntity parent) {
    return new CategoryResponse(
        category.getId(),
        category.getSlug(),
        category.getName(),
        category.getDescription(),
        parent == null ? null : parent.getId(),
        parent == null ? null : parent.getSlug(),
        category.isActive());
  }

  private static List<ProductImageResponse> toImages(List<ProductImageEntity> images) {
    return images.stream().map(CatalogService::toImageResponse).toList();
  }

  private static ProductImageResponse toImageResponse(ProductImageEntity image) {
    return new ProductImageResponse(
        image.getId(),
        "/api/catalog/images/" + image.getId(),
        image.getAltText(),
        image.getContentType(),
        image.getDisplayOrder());
  }

  private static ProductAttributeResponse toAttributeResponse(ProductAttributeEntity attribute) {
    return new ProductAttributeResponse(
        attribute.getAttributeName(), attribute.getAttributeValue());
  }

  private static List<ProductAttributeResponse> toAttributeResponses(
      List<NormalizedAttribute> attributes) {
    return attributes.stream()
        .map(attribute -> new ProductAttributeResponse(attribute.name(), attribute.value()))
        .toList();
  }

  private static String normalizeSlug(String slug) {
    return trim(slug).toLowerCase(Locale.ROOT);
  }

  private static String normalizeSku(String sku) {
    return trim(sku).toUpperCase(Locale.ROOT);
  }

  private static String trim(String value) {
    return value == null ? null : value.trim();
  }

  private static String blankToNull(String value) {
    String trimmed = trim(value);
    return trimmed == null || trimmed.isEmpty() ? null : trimmed;
  }

  private record NormalizedAttribute(String name, String value) {}
}
