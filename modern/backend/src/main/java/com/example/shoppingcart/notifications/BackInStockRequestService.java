package com.example.shoppingcart.notifications;

import com.example.shoppingcart.catalog.ProductEntity;
import com.example.shoppingcart.catalog.ProductRepository;
import com.example.shoppingcart.catalog.ProductStatus;
import com.example.shoppingcart.identity.AccountNotFoundException;
import com.example.shoppingcart.identity.UserEntity;
import com.example.shoppingcart.identity.UserRepository;
import com.example.shoppingcart.inventory.InventoryService;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BackInStockRequestService {
  private final BackInStockRequestRepository requestRepository;
  private final ProductRepository productRepository;
  private final UserRepository userRepository;
  private final InventoryService inventoryService;

  public BackInStockRequestService(
      BackInStockRequestRepository requestRepository,
      ProductRepository productRepository,
      UserRepository userRepository,
      InventoryService inventoryService) {
    this.requestRepository = requestRepository;
    this.productRepository = productRepository;
    this.userRepository = userRepository;
    this.inventoryService = inventoryService;
  }

  @Transactional
  public BackInStockRegistrationResult register(UUID userId, UUID productId) {
    UserEntity user = userRepository.findById(userId).orElseThrow(AccountNotFoundException::new);
    ProductEntity product =
        productRepository
            .findById(productId)
            .filter(candidate -> candidate.getStatus() == ProductStatus.ACTIVE)
            .orElseThrow(BackInStockProductUnavailableException::new);

    int availableQuantity = inventoryService.availableQuantityForUpdate(productId);
    var existing = findActiveRequest(productId, user.getEmail());
    if (existing.isPresent()) {
      BackInStockRequestEntity request = existing.get();
      return toResult(request, false);
    }
    if (availableQuantity > 0) {
      throw new BackInStockProductUnavailableException();
    }

    int inserted =
        requestRepository.insertActiveIfAbsent(
            UUID.randomUUID(), productId, userId, user.getEmail());
    BackInStockRequestEntity request =
        findActiveRequest(productId, user.getEmail())
            .orElseThrow(() -> new IllegalStateException("Back-in-stock request was not saved."));
    return toResult(request, inserted == 1);
  }

  @Transactional
  public BackInStockRegistrationResult get(UUID userId, UUID requestId) {
    BackInStockRequestEntity request =
        requestRepository
            .findByIdAndUser_Id(requestId, userId)
            .orElseThrow(BackInStockRequestNotFoundException::new);
    return toResult(request, false);
  }

  @Transactional
  public void cancel(UUID userId, UUID requestId) {
    BackInStockRequestEntity request =
        requestRepository
            .findByIdAndUser_Id(requestId, userId)
            .orElseThrow(BackInStockRequestNotFoundException::new);
    request.cancel();
  }

  private java.util.Optional<BackInStockRequestEntity> findActiveRequest(
      UUID productId, String email) {
    return requestRepository.findByProduct_IdAndEmailIgnoreCaseAndStatus(
        productId, email, BackInStockStatus.ACTIVE);
  }

  private BackInStockRegistrationResult toResult(
      BackInStockRequestEntity request, boolean created) {
    return new BackInStockRegistrationResult(
        request.getId(),
        request.getProduct().getId(),
        request.getStatus(),
        request.getCreatedAt(),
        created);
  }
}
