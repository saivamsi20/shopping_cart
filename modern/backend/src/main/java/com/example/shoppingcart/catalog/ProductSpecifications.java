package com.example.shoppingcart.catalog;

import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.data.jpa.domain.Specification;

final class ProductSpecifications {
  private ProductSpecifications() {}

  static Specification<ProductEntity> matching(
      boolean publicCatalog,
      ProductStatus status,
      String queryText,
      String categorySlug,
      String brand,
      BigDecimal minimumPrice,
      BigDecimal maximumPrice,
      List<AttributeFilter> attributes) {
    return (root, query, builder) -> {
      List<Predicate> predicates = new ArrayList<>();
      Join<ProductEntity, CategoryEntity> category = root.join("category", JoinType.LEFT);

      if (publicCatalog) {
        predicates.add(builder.equal(root.get("status"), ProductStatus.ACTIVE));
        predicates.add(
            builder.or(
                builder.isNull(root.get("category")), builder.isTrue(category.get("active"))));
      } else if (status != null) {
        predicates.add(builder.equal(root.get("status"), status));
      }

      if (queryText != null && !queryText.isBlank()) {
        String pattern = "%" + escapeLike(queryText.trim().toLowerCase(Locale.ROOT)) + "%";
        predicates.add(
            builder.or(
                builder.like(builder.lower(root.get("name")), pattern, '\\'),
                builder.like(builder.lower(root.get("description")), pattern, '\\'),
                builder.like(builder.lower(root.get("brand")), pattern, '\\'),
                builder.like(builder.lower(root.get("sku")), pattern, '\\')));
      }

      if (categorySlug != null && !categorySlug.isBlank()) {
        predicates.add(
            builder.equal(
                builder.lower(category.get("slug")), categorySlug.trim().toLowerCase(Locale.ROOT)));
      }
      if (brand != null && !brand.isBlank()) {
        predicates.add(
            builder.equal(builder.lower(root.get("brand")), brand.trim().toLowerCase(Locale.ROOT)));
      }
      if (minimumPrice != null) {
        predicates.add(builder.greaterThanOrEqualTo(root.get("price"), minimumPrice));
      }
      if (maximumPrice != null) {
        predicates.add(builder.lessThanOrEqualTo(root.get("price"), maximumPrice));
      }

      for (AttributeFilter attribute : attributes) {
        Subquery<java.util.UUID> subquery = query.subquery(java.util.UUID.class);
        Root<ProductAttributeEntity> attributeRoot = subquery.from(ProductAttributeEntity.class);
        subquery.select(attributeRoot.get("product").get("id"));
        subquery.where(
            builder.equal(attributeRoot.get("product").get("id"), root.get("id")),
            builder.equal(
                builder.lower(attributeRoot.get("attributeName")), attribute.name().toLowerCase()),
            builder.equal(
                builder.lower(attributeRoot.get("attributeValue")),
                attribute.value().toLowerCase()));
        predicates.add(builder.exists(subquery));
      }

      return builder.and(predicates.toArray(Predicate[]::new));
    };
  }

  private static String escapeLike(String value) {
    return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
  }

  record AttributeFilter(String name, String value) {}
}
