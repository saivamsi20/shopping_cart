package com.example.shoppingcart.orders;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.shoppingcart.cart.CartEntity;
import com.example.shoppingcart.cart.CartItemEntity;
import com.example.shoppingcart.cart.CartItemRepository;
import com.example.shoppingcart.cart.CartRepository;
import com.example.shoppingcart.cart.CartStatus;
import com.example.shoppingcart.catalog.CatalogService;
import com.example.shoppingcart.catalog.CheckoutProductSnapshot;
import com.example.shoppingcart.identity.UserEntity;
import com.example.shoppingcart.identity.UserRepository;
import com.example.shoppingcart.inventory.InventoryReservationLine;
import com.example.shoppingcart.inventory.InventoryReservationReceipt;
import com.example.shoppingcart.inventory.InventoryReservationService;
import com.example.shoppingcart.orders.api.CheckoutRequest;
import com.example.shoppingcart.orders.api.ShippingAddress;
import com.example.shoppingcart.orders.payment.PaymentOutcome;
import com.example.shoppingcart.orders.payment.PaymentProvider;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class CheckoutServiceTest {
  @Test
  void approvedPaymentConsumesReservationAndConvertsCart() {
    Fixture fixture = new Fixture(true);

    var pending = fixture.service.checkout(fixture.userId, "test-key-001", fixture.request);
    var response =
        fixture.service.recordPaymentOutcome(
            pending.orderId(), new PaymentOutcome(true, "test-payment-reference"));

    assertEquals(OrderStatus.CONFIRMED, response.orderStatus());
    assertEquals(PaymentStatus.CAPTURED, response.paymentStatus());
    assertEquals(new BigDecimal("25.00"), response.totalAmount());
    assertEquals(CartStatus.CONVERTED, fixture.cart.getStatus());
    verify(fixture.reservations).consume(fixture.reservationId);
    verify(fixture.reservations, never()).release(fixture.reservationId);
  }

  @Test
  void declinedPaymentReleasesReservationAndKeepsCartActive() {
    Fixture fixture = new Fixture(false);

    var pending = fixture.service.checkout(fixture.userId, "test-key-002", fixture.request);
    var response =
        fixture.service.recordPaymentOutcome(
            pending.orderId(), new PaymentOutcome(false, "test-payment-reference"));

    assertEquals(OrderStatus.PAYMENT_FAILED, response.orderStatus());
    assertEquals(PaymentStatus.FAILED, response.paymentStatus());
    assertEquals(CartStatus.ACTIVE, fixture.cart.getStatus());
    verify(fixture.reservations).release(fixture.reservationId);
    verify(fixture.reservations, never()).consume(fixture.reservationId);
  }

  private static final class Fixture {
    private final UUID userId = UUID.randomUUID();
    private final UUID productId = UUID.randomUUID();
    private final UUID cartId = UUID.randomUUID();
    private final UUID orderId = UUID.randomUUID();
    private final UUID reservationId = UUID.randomUUID();
    private final AtomicReference<OrderEntity> savedOrder = new AtomicReference<>();
    private final AtomicReference<PaymentRecordEntity> savedPayment = new AtomicReference<>();
    private final UserEntity user = mock(UserEntity.class);
    private final CartEntity cart = new CartEntity(user);
    private final InventoryReservationService reservations =
        mock(InventoryReservationService.class);
    private final CheckoutRequest request =
        new CheckoutRequest(
            new ShippingAddress(
                "Test Customer", "1 Test Street", null, "Test City", "Test Region", "12345", "US"));
    private final CheckoutService service;

    private Fixture(boolean approved) {
      ReflectionTestUtils.setField(cart, "id", cartId);
      UserRepository users = mock(UserRepository.class);
      CartRepository carts = mock(CartRepository.class);
      CartItemRepository cartItems = mock(CartItemRepository.class);
      CatalogService catalog = mock(CatalogService.class);
      OrderRepository orders = mock(OrderRepository.class);
      OrderItemRepository orderItems = mock(OrderItemRepository.class);
      PaymentRecordRepository payments = mock(PaymentRecordRepository.class);
      PaymentProvider provider = mock(PaymentProvider.class);
      OrderLifecycleRecorder lifecycleRecorder = mock(OrderLifecycleRecorder.class);

      when(users.lockById(userId)).thenReturn(Optional.of(user));
      when(orders.findByUser_IdAndIdempotencyKey(
              userId, approved ? "test-key-001" : "test-key-002"))
          .thenReturn(Optional.empty());
      when(carts.findByUser_IdAndStatus(userId, CartStatus.ACTIVE)).thenReturn(Optional.of(cart));
      when(cartItems.findAllByCart_IdOrderByCreatedAtAsc(cartId))
          .thenReturn(List.of(new CartItemEntity(cart, productId, 2)));
      when(catalog.checkoutProducts(Set.of(productId)))
          .thenReturn(
              Map.of(
                  productId,
                  new CheckoutProductSnapshot(
                      productId,
                      "TEST-SKU",
                      "Test Product",
                      new BigDecimal("12.50"),
                      "USD",
                      true)));
      when(reservations.reserve(List.of(new InventoryReservationLine(productId, 2))))
          .thenReturn(
              new InventoryReservationReceipt(reservationId, Instant.now().plusSeconds(900)));
      when(reservations.consume(reservationId)).thenReturn(true);
      when(orders.saveAndFlush(any(OrderEntity.class)))
          .thenAnswer(invocation -> {
            OrderEntity order = invocation.getArgument(0);
            ReflectionTestUtils.setField(order, "id", orderId);
            ReflectionTestUtils.setField(order, "createdAt", Instant.now());
            savedOrder.set(order);
            return order;
          });
      when(payments.saveAndFlush(any(PaymentRecordEntity.class)))
          .thenAnswer(invocation -> {
            PaymentRecordEntity payment = invocation.getArgument(0);
            savedPayment.set(payment);
            return payment;
          });
      when(orders.lockById(orderId)).thenAnswer(invocation -> Optional.of(savedOrder.get()));
      when(payments.findByOrder_Id(orderId))
          .thenAnswer(invocation -> Optional.of(savedPayment.get()));
      when(orderItems.findAllByOrder_IdOrderByCreatedAtAsc(orderId)).thenReturn(List.of());
      when(carts.findById(cartId)).thenReturn(Optional.of(cart));
      when(provider.providerCode()).thenReturn("TEST_MOCK");
      when(provider.supportsCurrency(anyString())).thenReturn(true);

      service =
          new CheckoutService(
              users,
              carts,
              cartItems,
              catalog,
              reservations,
              orders,
              orderItems,
              payments,
              provider,
              lifecycleRecorder);
    }
  }
}
