package com.example.shoppingcart.catalog;

import com.example.shoppingcart.common.persistence.AuditedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;

@Entity
@Table(name = "products")
public class ProductEntity extends AuditedEntity {
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "category_id")
  private CategoryEntity category;

  @Column(name = "sku", nullable = false, unique = true, length = 80)
  private String sku;

  @Column(name = "slug", nullable = false, unique = true, length = 160)
  private String slug;

  @Column(name = "name", nullable = false, length = 180)
  private String name;

  @Column(name = "description", columnDefinition = "text")
  private String description;

  @Column(name = "brand", length = 120)
  private String brand;

  @Column(name = "price", nullable = false, precision = 12, scale = 2)
  private BigDecimal price;

  @Column(name = "currency", nullable = false, length = 3)
  private String currency;

  @Enumerated(EnumType.STRING)
  @Column(name = "status", nullable = false, length = 24)
  private ProductStatus status;

  protected ProductEntity() {}

  public ProductEntity(
      CategoryEntity category,
      String sku,
      String slug,
      String name,
      String description,
      String brand,
      BigDecimal price,
      String currency,
      ProductStatus status) {
    update(category, sku, slug, name, description, brand, price, currency, status);
  }

  public void update(
      CategoryEntity category,
      String sku,
      String slug,
      String name,
      String description,
      String brand,
      BigDecimal price,
      String currency,
      ProductStatus status) {
    this.category = category;
    this.sku = sku;
    this.slug = slug;
    this.name = name;
    this.description = description;
    this.brand = brand;
    this.price = price;
    this.currency = currency;
    this.status = status;
  }

  public void archive() {
    status = ProductStatus.ARCHIVED;
  }

  public CategoryEntity getCategory() {
    return category;
  }

  public String getSku() {
    return sku;
  }

  public String getSlug() {
    return slug;
  }

  public String getName() {
    return name;
  }

  public String getDescription() {
    return description;
  }

  public String getBrand() {
    return brand;
  }

  public BigDecimal getPrice() {
    return price;
  }

  public String getCurrency() {
    return currency;
  }

  public ProductStatus getStatus() {
    return status;
  }
}
