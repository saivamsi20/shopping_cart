package com.example.shoppingcart.cart;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.shoppingcart.cart.api.CartResponse;
import com.example.shoppingcart.catalog.CartProductSnapshot;
import com.example.shoppingcart.catalog.CatalogService;
import com.example.shoppingcart.identity.UserEntity;
import com.example.shoppingcart.identity.UserRepository;
import com.example.shoppingcart.inventory.InventoryService;
import com.example.shoppingcart.inventory.InventorySnapshot;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class CartServiceTest {
  @Test
  void addUsesCatalogPriceAndReturnsCalculatedLineTotal() {
    UUID userId = UUID.randomUUID();
    UUID productId = UUID.randomUUID();
    UUID cartId = UUID.randomUUID();
    BigDecimal currentPrice = new BigDecimal("14.25");
    UserEntity account = mock(UserEntity.class);
    CartEntity cart = new CartEntity(account);
    ReflectionTestUtils.setField(cart, "id", cartId);
    CartRepository carts = mock(CartRepository.class);
    CartItemRepository items = mock(CartItemRepository.class);
    UserRepository users = mock(UserRepository.class);
    CatalogService catalog = mock(CatalogService.class);
    InventoryService inventory = mock(InventoryService.class);
    List<CartItemEntity> storedItems = new ArrayList<>();

    when(users.lockById(userId)).thenReturn(Optional.of(account));
    when(carts.findByUser_IdAndStatus(userId, CartStatus.ACTIVE)).thenReturn(Optional.empty());
    when(carts.saveAndFlush(any(CartEntity.class))).thenReturn(cart);
    when(items.save(any(CartItemEntity.class)))
        .thenAnswer(invocation -> {
          CartItemEntity item = invocation.getArgument(0);
          storedItems.add(item);
          return item;
        });
    when(items.findAllByCart_IdOrderByCreatedAtAsc(cartId)).thenAnswer(ignored -> storedItems);
    CartProductSnapshot product =
        new CartProductSnapshot(productId, "blue-shirt", "Blue Shirt", currentPrice, "USD", true);
    when(catalog.getCartProduct(productId)).thenReturn(product);
    when(catalog.cartProducts(Set.of(productId))).thenReturn(Map.of(productId, product));
    when(inventory.availableQuantityForUpdate(productId)).thenReturn(4);
    when(inventory.getInventories(any()))
        .thenReturn(Map.of(productId, new InventorySnapshot(4, 0, 4, Instant.now())));

    CartResponse response =
        new CartService(carts, items, users, catalog, inventory).addItem(userId, productId, 3);

    assertEquals(cartId, response.id());
    assertEquals(1, response.items().size());
    assertEquals(currentPrice, response.items().getFirst().unitPrice());
    assertEquals(new BigDecimal("42.75"), response.items().getFirst().lineTotal());
    assertEquals(4, response.items().getFirst().availableQuantity());
    assertEquals(true, response.items().getFirst().stockSufficient());
    assertEquals(3, storedItems.getFirst().getQuantity());
  }

  @Test
  void addRejectsQuantityAboveCurrentStockBeforeCreatingCart() {
    UUID userId = UUID.randomUUID();
    UUID productId = UUID.randomUUID();
    UserEntity account = mock(UserEntity.class);
    CartRepository carts = mock(CartRepository.class);
    CartItemRepository items = mock(CartItemRepository.class);
    UserRepository users = mock(UserRepository.class);
    CatalogService catalog = mock(CatalogService.class);
    InventoryService inventory = mock(InventoryService.class);

    when(users.lockById(userId)).thenReturn(Optional.of(account));
    when(catalog.getCartProduct(productId))
        .thenReturn(
            new CartProductSnapshot(
                productId, "blue-shirt", "Blue Shirt", new BigDecimal("14.25"), "USD", true));
    when(inventory.availableQuantityForUpdate(productId)).thenReturn(2);

    CartService service = new CartService(carts, items, users, catalog, inventory);
    CartStockConflictException exception =
        assertThrows(CartStockConflictException.class, () -> service.addItem(userId, productId, 3));

    assertEquals(2, exception.getAvailableQuantity());
    verify(carts, never()).saveAndFlush(any(CartEntity.class));
  }
}
