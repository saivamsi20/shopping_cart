package com.example.shoppingcart.catalog;

import com.example.shoppingcart.common.persistence.AuditedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "product_attributes")
public class ProductAttributeEntity extends AuditedEntity {
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "product_id", nullable = false)
  private ProductEntity product;

  @Column(name = "attribute_name", nullable = false, length = 80)
  private String attributeName;

  @Column(name = "attribute_value", nullable = false, length = 240)
  private String attributeValue;

  protected ProductAttributeEntity() {}

  public ProductAttributeEntity(
      ProductEntity product, String attributeName, String attributeValue) {
    this.product = product;
    this.attributeName = attributeName;
    this.attributeValue = attributeValue;
  }

  public ProductEntity getProduct() {
    return product;
  }

  public String getAttributeName() {
    return attributeName;
  }

  public String getAttributeValue() {
    return attributeValue;
  }
}
