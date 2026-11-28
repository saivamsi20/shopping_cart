package com.example.shoppingcart.identity;

import com.example.shoppingcart.common.persistence.AuditedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "app_users")
public class UserEntity extends AuditedEntity {
  @Column(name = "email", nullable = false, length = 320)
  private String email;

  @Column(name = "normalized_email", nullable = false, unique = true, length = 320)
  private String normalizedEmail;

  @Column(name = "password_hash", nullable = false, length = 255)
  private String passwordHash;

  @Column(name = "full_name", nullable = false, length = 120)
  private String fullName;

  @Column(name = "enabled", nullable = false)
  private boolean enabled = true;

  @ManyToMany(fetch = FetchType.LAZY)
  @JoinTable(
      name = "user_roles",
      joinColumns = @JoinColumn(name = "user_id"),
      inverseJoinColumns = @JoinColumn(name = "role_code"))
  private Set<RoleEntity> roles = new HashSet<>();

  protected UserEntity() {}

  public static UserEntity register(
      String email, String normalizedEmail, String passwordHash, String fullName, RoleEntity role) {
    UserEntity user = new UserEntity();
    user.email = email;
    user.normalizedEmail = normalizedEmail;
    user.passwordHash = passwordHash;
    user.fullName = fullName;
    user.enabled = true;
    user.roles.add(role);
    return user;
  }

  public void updateProfile(String email, String normalizedEmail, String fullName) {
    this.email = email;
    this.normalizedEmail = normalizedEmail;
    this.fullName = fullName;
  }

  public String getEmail() {
    return email;
  }

  public String getNormalizedEmail() {
    return normalizedEmail;
  }

  public String getPasswordHash() {
    return passwordHash;
  }

  public String getFullName() {
    return fullName;
  }

  public boolean isEnabled() {
    return enabled;
  }

  public Set<RoleEntity> getRoles() {
    return roles;
  }
}
