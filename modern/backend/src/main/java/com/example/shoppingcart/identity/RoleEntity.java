package com.example.shoppingcart.identity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "roles")
public class RoleEntity {
  @Id
  @Column(name = "role_code", nullable = false, length = 40)
  private String roleCode;

  @Column(name = "description", nullable = false, length = 160)
  private String description;

  protected RoleEntity() {}

  public String getRoleCode() {
    return roleCode;
  }

  public String getDescription() {
    return description;
  }
}
