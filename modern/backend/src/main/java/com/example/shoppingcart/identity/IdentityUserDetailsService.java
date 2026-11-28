package com.example.shoppingcart.identity;

import java.util.List;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class IdentityUserDetailsService implements UserDetailsService {
  private final UserRepository userRepository;

  public IdentityUserDetailsService(UserRepository userRepository) {
    this.userRepository = userRepository;
  }

  @Override
  @Transactional(readOnly = true)
  public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
    UserEntity user =
        userRepository
            .findByNormalizedEmail(EmailAddress.normalize(email))
            .orElseThrow(() -> new UsernameNotFoundException("User not found"));

    List<String> roleCodes =
        user.getRoles().stream().map(RoleEntity::getRoleCode).sorted().toList();
    return new UserPrincipal(
        user.getId(),
        user.getEmail(),
        user.getNormalizedEmail(),
        user.getFullName(),
        user.getPasswordHash(),
        user.isEnabled(),
        roleCodes);
  }
}
