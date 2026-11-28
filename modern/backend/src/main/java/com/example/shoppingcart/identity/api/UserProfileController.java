package com.example.shoppingcart.identity.api;

import com.example.shoppingcart.identity.UserAccountService;
import com.example.shoppingcart.identity.UserPrincipal;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users/me")
public class UserProfileController {
  private final UserAccountService userAccountService;

  public UserProfileController(UserAccountService userAccountService) {
    this.userAccountService = userAccountService;
  }

  @GetMapping
  public AccountResponse getProfile(@AuthenticationPrincipal UserPrincipal user) {
    return userAccountService.getProfile(user.getId());
  }

  @PatchMapping
  public AccountResponse updateProfile(
      @AuthenticationPrincipal UserPrincipal user,
      @Valid @RequestBody UpdateProfileRequest request) {
    return userAccountService.updateProfile(user.getId(), request);
  }
}
