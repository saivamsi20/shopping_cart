package com.example.shoppingcart.catalog;

import com.example.shoppingcart.common.persistence.AuditedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "product_images")
public class ProductImageEntity extends AuditedEntity {
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "product_id", nullable = false)
  private ProductEntity product;

  @Column(name = "storage_key", nullable = false, length = 500)
  private String storageKey;

  @Column(name = "content_type", nullable = false, length = 120)
  private String contentType;

  @Column(name = "alt_text", nullable = false, length = 240)
  private String altText;

  @Column(name = "display_order", nullable = false)
  private int displayOrder;

  protected ProductImageEntity() {}

  public ProductImageEntity(
      ProductEntity product,
      String storageKey,
      String contentType,
      String altText,
      int displayOrder) {
    this.product = product;
    this.storageKey = storageKey;
    this.contentType = contentType;
    this.altText = altText;
    this.displayOrder = displayOrder;
  }

  public ProductEntity getProduct() {
    return product;
  }

  public String getStorageKey() {
    return storageKey;
  }

  public String getContentType() {
    return contentType;
  }

  public String getAltText() {
    return altText;
  }

  public int getDisplayOrder() {
    return displayOrder;
  }
}
