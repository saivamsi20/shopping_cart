package com.example.shoppingcart.identity;

import com.example.shoppingcart.identity.api.AccountResponse;
import com.example.shoppingcart.identity.api.RegisterRequest;
import com.example.shoppingcart.identity.api.UpdateProfileRequest;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserAccountService {
  private static final String CUSTOMER_ROLE = "CUSTOMER";
  private static final int MAX_BCRYPT_PASSWORD_BYTES = 72;

  private final UserRepository userRepository;
  private final RoleRepository roleRepository;
  private final PasswordEncoder passwordEncoder;
  private final ApplicationEventPublisher eventPublisher;

  public UserAccountService(
      UserRepository userRepository,
      RoleRepository roleRepository,
      PasswordEncoder passwordEncoder,
      ApplicationEventPublisher eventPublisher) {
    this.userRepository = userRepository;
    this.roleRepository = roleRepository;
    this.passwordEncoder = passwordEncoder;
    this.eventPublisher = eventPublisher;
  }

  @Transactional
  public AccountResponse register(RegisterRequest request) {
    String email = request.email().trim();
    String normalizedEmail = EmailAddress.normalize(email);
    validatePasswordByteLength(request.password());
    ensureEmailAvailable(normalizedEmail, null);

    RoleEntity customerRole =
        roleRepository
            .findById(CUSTOMER_ROLE)
            .orElseThrow(() -> new IllegalStateException("Customer role is missing"));
    UserEntity user =
        UserEntity.register(
            email,
            normalizedEmail,
            passwordEncoder.encode(request.password()),
            request.fullName().trim(),
            customerRole);

    UserEntity saved = saveWithEmailConflictHandling(user);
    eventPublisher.publishEvent(new AccountRegisteredEvent(saved.getId()));
    return AccountResponse.from(saved);
  }

  @Transactional(readOnly = true)
  public AccountResponse getProfile(UUID userId) {
    return AccountResponse.from(findUser(userId));
  }

  @Transactional
  public AccountResponse updateProfile(UUID userId, UpdateProfileRequest request) {
    UserEntity user = findUser(userId);
    String email = request.email().trim();
    String normalizedEmail = EmailAddress.normalize(email);
    ensureEmailAvailable(normalizedEmail, userId);

    user.updateProfile(email, normalizedEmail, request.fullName().trim());
    return AccountResponse.from(saveWithEmailConflictHandling(user));
  }

  private UserEntity findUser(UUID id) {
    return userRepository.findById(id).orElseThrow(AccountNotFoundException::new);
  }

  private void ensureEmailAvailable(String normalizedEmail, UUID currentUserId) {
    userRepository
        .findByNormalizedEmail(normalizedEmail)
        .filter(user -> !user.getId().equals(currentUserId))
        .ifPresent(user -> {
          throw new EmailAlreadyRegisteredException();
        });
  }

  private UserEntity saveWithEmailConflictHandling(UserEntity user) {
    try {
      return userRepository.saveAndFlush(user);
    } catch (DataIntegrityViolationException exception) {
      if (hasUniqueConstraintViolation(exception)) {
        throw new EmailAlreadyRegisteredException();
      }
      throw exception;
    }
  }

  private boolean hasUniqueConstraintViolation(Throwable exception) {
    for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
      if (cause instanceof SQLException sqlException
          && "23505".equals(sqlException.getSQLState())) {
        return true;
      }
    }
    return false;
  }

  private void validatePasswordByteLength(String password) {
    if (password.getBytes(StandardCharsets.UTF_8).length > MAX_BCRYPT_PASSWORD_BYTES) {
      throw new PasswordLengthException();
    }
  }
}
