package com.example.shoppingcart.orders;

import com.example.shoppingcart.cart.CartEntity;
import com.example.shoppingcart.cart.CartItemEntity;
import com.example.shoppingcart.cart.CartItemRepository;
import com.example.shoppingcart.cart.CartRepository;
import com.example.shoppingcart.cart.CartStatus;
import com.example.shoppingcart.catalog.CatalogService;
import com.example.shoppingcart.catalog.CheckoutProductSnapshot;
import com.example.shoppingcart.identity.AccountNotFoundException;
import com.example.shoppingcart.identity.UserEntity;
import com.example.shoppingcart.identity.UserRepository;
import com.example.shoppingcart.inventory.InsufficientStockException;
import com.example.shoppingcart.inventory.InventoryNotFoundException;
import com.example.shoppingcart.inventory.InventoryReservationLine;
import com.example.shoppingcart.inventory.InventoryReservationReceipt;
import com.example.shoppingcart.inventory.InventoryReservationService;
import com.example.shoppingcart.orders.api.CheckoutItemResponse;
import com.example.shoppingcart.orders.api.CheckoutRequest;
import com.example.shoppingcart.orders.api.CheckoutResponse;
import com.example.shoppingcart.orders.api.ShippingAddress;
import com.example.shoppingcart.orders.payment.PaymentCommand;
import com.example.shoppingcart.orders.payment.PaymentOutcome;
import com.example.shoppingcart.orders.payment.PaymentProvider;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CheckoutService {
  private static final int MAX_ORDER_ITEMS = 50;
  private static final int MAX_ITEM_QUANTITY = 999;
  private static final BigDecimal ZERO = new BigDecimal("0.00");

  private final UserRepository userRepository;
  private final CartRepository cartRepository;
  private final CartItemRepository cartItemRepository;
  private final CatalogService catalogService;
  private final InventoryReservationService reservationService;
  private final OrderRepository orderRepository;
  private final OrderItemRepository orderItemRepository;
  private final PaymentRecordRepository paymentRecordRepository;
  private final PaymentProvider paymentProvider;
  private final OrderLifecycleRecorder lifecycleRecorder;

  public CheckoutService(
      UserRepository userRepository,
      CartRepository cartRepository,
      CartItemRepository cartItemRepository,
      CatalogService catalogService,
      InventoryReservationService reservationService,
      OrderRepository orderRepository,
      OrderItemRepository orderItemRepository,
      PaymentRecordRepository paymentRecordRepository,
      PaymentProvider paymentProvider,
      OrderLifecycleRecorder lifecycleRecorder) {
    this.userRepository = userRepository;
    this.cartRepository = cartRepository;
    this.cartItemRepository = cartItemRepository;
    this.catalogService = catalogService;
    this.reservationService = reservationService;
    this.orderRepository = orderRepository;
    this.orderItemRepository = orderItemRepository;
    this.paymentRecordRepository = paymentRecordRepository;
    this.paymentProvider = paymentProvider;
    this.lifecycleRecorder = lifecycleRecorder;
  }

  /**
   * The configured provider is a local mock, so it performs no external I/O in this transaction.
   */
  @Transactional
  public CheckoutResponse checkout(UUID userId, String rawIdempotencyKey, CheckoutRequest request) {
    String idempotencyKey = validateIdempotencyKey(rawIdempotencyKey);
    NormalizedAddress address = normalizeAddress(request);
    String fingerprint = fingerprint(address);
    UserEntity user = userRepository.lockById(userId).orElseThrow(AccountNotFoundException::new);

    OrderEntity existing =
        orderRepository.findByUser_IdAndIdempotencyKey(userId, idempotencyKey).orElse(null);
    if (existing != null) {
      if (!fingerprint.equals(existing.getCheckoutFingerprint())) {
        throw new CheckoutConflictException(
            "This idempotency key was already used with a different shipping address.");
      }
      return existingResponse(existing);
    }

    CartEntity cart =
        cartRepository
            .findByUser_IdAndStatus(userId, CartStatus.ACTIVE)
            .orElseThrow(CheckoutCartEmptyException::new);
    List<CartItemEntity> cartItems =
        cartItemRepository.findAllByCart_IdOrderByCreatedAtAsc(cart.getId());
    if (cartItems.isEmpty()) {
      throw new CheckoutCartEmptyException();
    }
    if (cartItems.size() > MAX_ORDER_ITEMS) {
      throw new InvalidCheckoutRequestException(
          "A checkout may contain at most " + MAX_ORDER_ITEMS + " different products.");
    }

    List<UUID> productIds = cartItems.stream().map(CartItemEntity::getProductId).toList();
    Map<UUID, CheckoutProductSnapshot> products =
        catalogService.checkoutProducts(Set.copyOf(productIds));
    String currency = null;
    BigDecimal subtotal = ZERO;
    for (CartItemEntity item : cartItems) {
      if (item.getQuantity() < 1 || item.getQuantity() > MAX_ITEM_QUANTITY) {
        throw new CheckoutConflictException("A cart quantity is outside the checkout limit.");
      }
      CheckoutProductSnapshot product = products.get(item.getProductId());
      if (product == null) {
        throw new CheckoutProductNotFoundException();
      }
      if (!product.availableForSale()) {
        throw new CheckoutConflictException("A cart product is no longer available for sale.");
      }
      if (currency == null) {
        currency = product.currency();
      } else if (!currency.equals(product.currency())) {
        throw new CheckoutConflictException("All items in an order must use the same currency.");
      }
      subtotal = subtotal.add(product.price().multiply(BigDecimal.valueOf(item.getQuantity())));
    }
    if (!paymentProvider.supportsCurrency(currency)) {
      throw new CheckoutConflictException(
          "The configured payment provider only accepts INR orders. Update the product prices and currency before checkout.");
    }
    if (subtotal.precision() > 12) {
      throw new InvalidCheckoutRequestException("The checkout total exceeds the supported limit.");
    }

    List<InventoryReservationLine> reservationLines =
        cartItems.stream()
            .map(item -> new InventoryReservationLine(item.getProductId(), item.getQuantity()))
            .toList();
    InventoryReservationReceipt reservation;
    try {
      reservation = reservationService.reserve(reservationLines);
    } catch (InsufficientStockException exception) {
      throw new CheckoutConflictException(
          "Stock changed while checking out. Refresh the cart and try again.");
    } catch (InventoryNotFoundException exception) {
      throw new CheckoutConflictException(
          "Inventory is not available for one of the cart products.");
    }

    BigDecimal shippingAmount = ZERO;
    BigDecimal totalAmount = subtotal.add(shippingAmount);
    OrderEntity order =
        orderRepository.saveAndFlush(
            new OrderEntity(
                user,
                cart.getId(),
                reservation.reservationId(),
                idempotencyKey,
                fingerprint,
                currency,
                subtotal,
                shippingAmount,
                totalAmount,
                address.recipient(),
                address.addressLine1(),
                address.addressLine2(),
                address.city(),
                address.region(),
                address.postalCode(),
                address.countryCode()));
    lifecycleRecorder.recordStatusChange(
        order, null, OrderStatus.PENDING_PAYMENT, userId, OrderStatusChangeSource.CUSTOMER);

    List<OrderItemEntity> orderItems =
        cartItems.stream()
            .map(item -> {
              CheckoutProductSnapshot product = products.get(item.getProductId());
              BigDecimal lineTotal =
                  product.price().multiply(BigDecimal.valueOf(item.getQuantity()));
              return new OrderItemEntity(
                  order,
                  product.id(),
                  product.name(),
                  product.sku(),
                  item.getQuantity(),
                  product.price(),
                  lineTotal);
            })
            .toList();
    orderItemRepository.saveAll(orderItems);

    String paymentIdempotencyKey = order.getId().toString();
    PaymentRecordEntity payment =
        paymentRecordRepository.saveAndFlush(
            new PaymentRecordEntity(
                order,
                paymentProvider.providerCode(),
                paymentIdempotencyKey,
                totalAmount,
                currency,
                reservation.expiresAt()));
    return toResponse(order, payment, orderItems);
  }

  @Transactional(readOnly = true)
  public PaymentCommand paymentCommand(UUID userId, UUID orderId) {
    OrderEntity order =
        orderRepository
            .findByIdAndUser_Id(orderId, userId)
            .orElseThrow(OrderNotFoundException::new);
    PaymentRecordEntity payment =
        paymentRecordRepository
            .findByOrder_Id(orderId)
            .orElseThrow(() -> new IllegalStateException("Order payment record is missing."));
    if (order.getStatus() != OrderStatus.PENDING_PAYMENT
        || payment.getStatus() != PaymentStatus.PENDING) {
      throw new CheckoutConflictException("This order is no longer awaiting payment.");
    }
    if (payment.getCheckoutUrl() != null) {
      return null;
    }
    return new PaymentCommand(
        orderId,
        payment.getIdempotencyKey(),
        payment.getAmount(),
        payment.getCurrency(),
        payment.getExpiresAt());
  }

  @Transactional
  public CheckoutResponse recordPaymentOutcome(UUID orderId, PaymentOutcome outcome) {
    if (outcome == null) {
      throw new IllegalStateException("The payment provider returned no outcome.");
    }
    OrderEntity order = orderRepository.lockById(orderId).orElseThrow(OrderNotFoundException::new);
    PaymentRecordEntity payment =
        paymentRecordRepository
            .findByOrder_Id(orderId)
            .orElseThrow(() -> new IllegalStateException("Order payment record is missing."));
    List<OrderItemEntity> items = orderItemRepository.findAllByOrder_IdOrderByCreatedAtAsc(orderId);
    if (payment.getStatus() != PaymentStatus.PENDING) {
      return toResponse(order, payment, items);
    }
    if (outcome.checkoutUrl() != null) {
      payment.attachCheckout(
          outcome.providerReference(), outcome.checkoutUrl(), outcome.checkoutExpiresAt());
      return toResponse(order, payment, items);
    }

    if (outcome.approved()) {
      boolean reservedStockConsumed;
      try {
        reservedStockConsumed = reservationService.consume(order.getInventoryReservationId());
      } catch (com.example.shoppingcart.inventory.InventoryConflictException
          | com.example.shoppingcart.inventory.InventoryReservationNotFoundException
              expiredReservation) {
        reservedStockConsumed = false;
      }
      if (!reservedStockConsumed) {
        OrderStatus previousStatus = order.getStatus();
        payment.markRefundRequired(outcome.providerReference(), outcome.providerPaymentId());
        order.markPaymentReviewRequired();
        lifecycleRecorder.recordStatusChange(
            order,
            previousStatus,
            OrderStatus.PAYMENT_REVIEW,
            null,
            OrderStatusChangeSource.PAYMENT_PROVIDER);
        return toResponse(order, payment, items);
      }
      payment.markCaptured(outcome.providerReference(), outcome.providerPaymentId());
      order.markConfirmed();
      CartEntity cart =
          cartRepository
              .findById(order.getCartId())
              .orElseThrow(() -> new IllegalStateException("The checkout cart is missing."));
      cart.markConverted();
      lifecycleRecorder.recordStatusChange(
          order,
          OrderStatus.PENDING_PAYMENT,
          OrderStatus.CONFIRMED,
          null,
          OrderStatusChangeSource.PAYMENT_PROVIDER);
    } else {
      reservationService.release(order.getInventoryReservationId());
      payment.markFailed(outcome.providerReference());
      order.markPaymentFailed();
      lifecycleRecorder.recordStatusChange(
          order,
          OrderStatus.PENDING_PAYMENT,
          OrderStatus.PAYMENT_FAILED,
          null,
          OrderStatusChangeSource.PAYMENT_PROVIDER);
    }
    return toResponse(order, payment, items);
  }

  private CheckoutResponse existingResponse(OrderEntity order) {
    PaymentRecordEntity payment =
        paymentRecordRepository
            .findByOrder_Id(order.getId())
            .orElseThrow(() -> new IllegalStateException("Order payment record is missing."));
    List<OrderItemEntity> items =
        orderItemRepository.findAllByOrder_IdOrderByCreatedAtAsc(order.getId());
    return toResponse(order, payment, items);
  }

  private CheckoutResponse toResponse(
      OrderEntity order, PaymentRecordEntity payment, List<OrderItemEntity> items) {
    return new CheckoutResponse(
        order.getId(),
        order.getStatus(),
        payment.getStatus(),
        order.getSubtotal(),
        order.getShippingAmount(),
        order.getTotalAmount(),
        order.getCurrency(),
        items.stream()
            .map(item ->
                new CheckoutItemResponse(
                    item.getProductId(),
                    item.getProductName(),
                    item.getSku(),
                    item.getQuantity(),
                    item.getUnitPrice(),
                    item.getLineTotal()))
            .toList(),
        order.getCreatedAt(),
        payment.getCheckoutUrl());
  }

  private String validateIdempotencyKey(String value) {
    if (value == null || !value.matches("[A-Za-z0-9._:-]{1,120}")) {
      throw new InvalidCheckoutRequestException(
          "Idempotency-Key must contain 1 to 120 letters, numbers, dots, underscores, colons, or hyphens.");
    }
    return value;
  }

  private NormalizedAddress normalizeAddress(CheckoutRequest request) {
    if (request == null || request.shippingAddress() == null) {
      throw new InvalidCheckoutRequestException("Shipping address is required.");
    }
    ShippingAddress address = request.shippingAddress();
    return new NormalizedAddress(
        trim(address.recipient()),
        trim(address.addressLine1()),
        blankToNull(address.addressLine2()),
        trim(address.city()),
        trim(address.region()),
        trim(address.postalCode()),
        trim(address.countryCode()).toUpperCase(Locale.ROOT));
  }

  private String fingerprint(NormalizedAddress address) {
    List<String> values =
        List.of(
            address.recipient(),
            address.addressLine1(),
            address.addressLine2() == null ? "" : address.addressLine2(),
            address.city(),
            address.region(),
            address.postalCode(),
            address.countryCode());
    String canonical =
        values.stream().map(value -> value.length() + ":" + value).collect(Collectors.joining());
    try {
      byte[] digest =
          MessageDigest.getInstance("SHA-256").digest(canonical.getBytes(StandardCharsets.UTF_8));
      return HexFormat.of().formatHex(digest);
    } catch (NoSuchAlgorithmException exception) {
      throw new IllegalStateException("SHA-256 is not available.", exception);
    }
  }

  private String trim(String value) {
    return value == null ? "" : value.trim();
  }

  private String blankToNull(String value) {
    String normalized = trim(value);
    return normalized.isEmpty() ? null : normalized;
  }

  private record NormalizedAddress(
      String recipient,
      String addressLine1,
      String addressLine2,
      String city,
      String region,
      String postalCode,
      String countryCode) {}
}
