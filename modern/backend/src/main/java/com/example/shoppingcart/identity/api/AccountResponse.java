package com.example.shoppingcart.identity.api;

import com.example.shoppingcart.identity.RoleEntity;
import com.example.shoppingcart.identity.UserEntity;
import com.example.shoppingcart.identity.UserPrincipal;
import java.util.List;
import java.util.UUID;

public record AccountResponse(UUID id, String email, String fullName, List<String> roles) {
  public static AccountResponse from(UserEntity user) {
    List<String> roles = user.getRoles().stream().map(RoleEntity::getRoleCode).sorted().toList();
    return new AccountResponse(user.getId(), user.getEmail(), user.getFullName(), roles);
  }

  public static AccountResponse from(UserPrincipal user) {
    return new AccountResponse(
        user.getId(), user.getEmail(), user.getFullName(), user.getRoleCodes());
  }
}
