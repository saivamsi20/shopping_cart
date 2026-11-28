package com.example.shoppingcart.catalog;

import com.example.shoppingcart.common.persistence.AuditedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "categories")
public class CategoryEntity extends AuditedEntity {
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "parent_id")
  private CategoryEntity parent;

  @Column(name = "slug", nullable = false, unique = true, length = 120)
  private String slug;

  @Column(name = "name", nullable = false, length = 120)
  private String name;

  @Column(name = "description", columnDefinition = "text")
  private String description;

  @Column(name = "active", nullable = false)
  private boolean active = true;

  protected CategoryEntity() {}

  public CategoryEntity(
      String slug, String name, String description, CategoryEntity parent, boolean active) {
    this.slug = slug;
    this.name = name;
    this.description = description;
    this.parent = parent;
    this.active = active;
  }

  public void update(
      String slug, String name, String description, CategoryEntity parent, boolean active) {
    this.slug = slug;
    this.name = name;
    this.description = description;
    this.parent = parent;
    this.active = active;
  }

  public void archive() {
    active = false;
  }

  public CategoryEntity getParent() {
    return parent;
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

  public boolean isActive() {
    return active;
  }
}
