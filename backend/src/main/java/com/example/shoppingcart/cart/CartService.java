package com.example.shoppingcart.cart;

import com.example.shoppingcart.cart.api.CartItemResponse;
import com.example.shoppingcart.cart.api.CartResponse;
import com.example.shoppingcart.catalog.CartProductSnapshot;
import com.example.shoppingcart.catalog.CatalogNotFoundException;
import com.example.shoppingcart.catalog.CatalogService;
import com.example.shoppingcart.identity.UserEntity;
import com.example.shoppingcart.identity.UserRepository;
import com.example.shoppingcart.inventory.InventoryNotFoundException;
import com.example.shoppingcart.inventory.InventoryService;
import com.example.shoppingcart.inventory.InventorySnapshot;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CartService {
  private static final int MAX_ITEM_QUANTITY = 999;

  private final CartRepository cartRepository;
  private final CartItemRepository cartItemRepository;
  private final UserRepository userRepository;
  private final CatalogService catalogService;
  private final InventoryService inventoryService;

  public CartService(
      CartRepository cartRepository,
      CartItemRepository cartItemRepository,
      UserRepository userRepository,
      CatalogService catalogService,
      InventoryService inventoryService) {
    this.cartRepository = cartRepository;
    this.cartItemRepository = cartItemRepository;
    this.userRepository = userRepository;
    this.catalogService = catalogService;
    this.inventoryService = inventoryService;
  }

  @Transactional(readOnly = true)
  public CartResponse getCart(UUID userId) {
    return cartRepository
        .findByUser_IdAndStatus(userId, CartStatus.ACTIVE)
        .map(this::toResponse)
        .orElseGet(() -> new CartResponse(null, List.of()));
  }

  @Transactional
  public CartResponse addItem(UUID userId, UUID productId, int quantity) {
    validateQuantity(quantity);
    UserEntity user = lockUser(userId);
    CartProductSnapshot product = requirePurchasableProduct(productId);
    int availableQuantity = availableQuantityForUpdate(productId);
    CartEntity cart = findActiveCart(userId).orElse(null);
    CartItemEntity item =
        cart == null
            ? null
            : cartItemRepository.findByCart_IdAndProductId(cart.getId(), productId).orElse(null);

    int updatedQuantity = quantity;
    if (item != null) {
      try {
        updatedQuantity = Math.addExact(item.getQuantity(), quantity);
      } catch (ArithmeticException exception) {
        throw new InvalidCartRequestException("Cart item quantity is too large.");
      }
    }
    validateQuantity(updatedQuantity);
    ensureStockAvailable(updatedQuantity, availableQuantity);

    if (cart == null) {
      cart = cartRepository.saveAndFlush(new CartEntity(user));
    }
    if (item == null) {
      cartItemRepository.save(new CartItemEntity(cart, product.id(), updatedQuantity));
    } else {
      item.setQuantity(updatedQuantity);
    }
    return toResponse(cart);
  }

  @Transactional
  public CartResponse updateItem(UUID userId, UUID productId, int quantity) {
    validateQuantity(quantity);
    lockUser(userId);
    CartEntity cart = findActiveCart(userId).orElseThrow(CartNotFoundException::new);
    CartItemEntity item =
        cartItemRepository
            .findByCart_IdAndProductId(cart.getId(), productId)
            .orElseThrow(CartNotFoundException::new);
    requirePurchasableProduct(productId);
    int availableQuantity = availableQuantityForUpdate(productId);
    ensureStockAvailable(quantity, availableQuantity);
    item.setQuantity(quantity);
    return toResponse(cart);
  }

  @Transactional
  public void removeItem(UUID userId, UUID productId) {
    lockUser(userId);
    findActiveCart(userId)
        .ifPresent(cart -> cartItemRepository.deleteByCart_IdAndProductId(cart.getId(), productId));
  }

  private CartResponse toResponse(CartEntity cart) {
    List<CartItemEntity> items =
        cartItemRepository.findAllByCart_IdOrderByCreatedAtAsc(cart.getId());
    if (items.isEmpty()) {
      return new CartResponse(cart.getId(), List.of());
    }

    Set<UUID> productIds =
        items.stream().map(CartItemEntity::getProductId).collect(Collectors.toSet());
    Map<UUID, CartProductSnapshot> products = catalogService.cartProducts(productIds);
    Map<UUID, InventorySnapshot> inventories = inventoryService.getInventories(productIds);
    List<CartItemResponse> responseItems =
        items.stream().map(item -> toResponse(item, products, inventories)).toList();
    return new CartResponse(cart.getId(), responseItems);
  }

  private CartItemResponse toResponse(
      CartItemEntity item,
      Map<UUID, CartProductSnapshot> products,
      Map<UUID, InventorySnapshot> inventories) {
    UUID productId = item.getProductId();
    CartProductSnapshot product = products.get(productId);
    if (product == null) {
      throw new CartProductNotFoundException();
    }
    InventorySnapshot inventory = inventories.get(productId);
    int availableQuantity = inventory == null ? 0 : inventory.availableQuantity();
    BigDecimal lineTotal = product.price().multiply(BigDecimal.valueOf(item.getQuantity()));
    return new CartItemResponse(
        productId,
        product.slug(),
        product.name(),
        item.getQuantity(),
        product.price(),
        product.currency(),
        lineTotal,
        availableQuantity,
        product.availableForSale(),
        product.availableForSale() && availableQuantity >= item.getQuantity());
  }

  private CartProductSnapshot requirePurchasableProduct(UUID productId) {
    CartProductSnapshot product;
    try {
      product = catalogService.getCartProduct(productId);
    } catch (CatalogNotFoundException exception) {
      throw new CartProductNotFoundException();
    }
    if (!product.availableForSale()) {
      throw new CartProductUnavailableException();
    }
    return product;
  }

  private int availableQuantityForUpdate(UUID productId) {
    try {
      return inventoryService.availableQuantityForUpdate(productId);
    } catch (InventoryNotFoundException exception) {
      throw new CartProductUnavailableException();
    }
  }

  private void ensureStockAvailable(int requestedQuantity, int availableQuantity) {
    if (requestedQuantity > availableQuantity) {
      throw new CartStockConflictException(availableQuantity);
    }
  }

  private void validateQuantity(int quantity) {
    if (quantity < 1 || quantity > MAX_ITEM_QUANTITY) {
      throw new InvalidCartRequestException(
          "Cart item quantity must be between 1 and " + MAX_ITEM_QUANTITY + ".");
    }
  }

  private UserEntity lockUser(UUID userId) {
    return userRepository.lockById(userId).orElseThrow(CartNotFoundException::new);
  }

  private java.util.Optional<CartEntity> findActiveCart(UUID userId) {
    return cartRepository.findByUser_IdAndStatus(userId, CartStatus.ACTIVE);
  }
}
