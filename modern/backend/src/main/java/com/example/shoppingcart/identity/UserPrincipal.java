package com.example.shoppingcart.identity;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

public final class UserPrincipal implements UserDetails, CredentialsContainer {
  private final UUID id;
  private final String email;
  private final String normalizedEmail;
  private final String fullName;
  private String passwordHash;
  private final boolean enabled;
  private final List<String> roleCodes;

  public UserPrincipal(
      UUID id,
      String email,
      String normalizedEmail,
      String fullName,
      String passwordHash,
      boolean enabled,
      List<String> roleCodes) {
    this.id = id;
    this.email = email;
    this.normalizedEmail = normalizedEmail;
    this.fullName = fullName;
    this.passwordHash = passwordHash;
    this.enabled = enabled;
    this.roleCodes = List.copyOf(roleCodes);
  }

  public UUID getId() {
    return id;
  }

  public String getEmail() {
    return email;
  }

  public String getFullName() {
    return fullName;
  }

  public List<String> getRoleCodes() {
    return roleCodes;
  }

  @Override
  public Collection<? extends GrantedAuthority> getAuthorities() {
    return roleCodes.stream().map(role -> new SimpleGrantedAuthority("ROLE_" + role)).toList();
  }

  @Override
  public String getPassword() {
    return passwordHash;
  }

  @Override
  public void eraseCredentials() {
    passwordHash = null;
  }

  @Override
  public String getUsername() {
    return normalizedEmail;
  }

  @Override
  public boolean isEnabled() {
    return enabled;
  }
}
