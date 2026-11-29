package com.example.shoppingcart.orders.payment;

import com.example.shoppingcart.cart.CartEntity;
import com.example.shoppingcart.cart.CartRepository;
import com.example.shoppingcart.inventory.InventoryConflictException;
import com.example.shoppingcart.inventory.InventoryReservationNotFoundException;
import com.example.shoppingcart.inventory.InventoryReservationService;
import com.example.shoppingcart.orders.OrderEntity;
import com.example.shoppingcart.orders.OrderLifecycleRecorder;
import com.example.shoppingcart.orders.OrderNotFoundException;
import com.example.shoppingcart.orders.OrderRepository;
import com.example.shoppingcart.orders.OrderStatus;
import com.example.shoppingcart.orders.OrderStatusChangeSource;
import com.example.shoppingcart.orders.PaymentRecordEntity;
import com.example.shoppingcart.orders.PaymentRecordRepository;
import com.example.shoppingcart.orders.PaymentStatus;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile("prod | razorpay")
public class RazorpayPaymentSettlementService {
  private final OrderRepository orderRepository;
  private final PaymentRecordRepository paymentRecordRepository;
  private final InventoryReservationService reservationService;
  private final CartRepository cartRepository;
  private final OrderLifecycleRecorder lifecycleRecorder;

  public RazorpayPaymentSettlementService(
      OrderRepository orderRepository,
      PaymentRecordRepository paymentRecordRepository,
      InventoryReservationService reservationService,
      CartRepository cartRepository,
      OrderLifecycleRecorder lifecycleRecorder) {
    this.orderRepository = orderRepository;
    this.paymentRecordRepository = paymentRecordRepository;
    this.reservationService = reservationService;
    this.cartRepository = cartRepository;
    this.lifecycleRecorder = lifecycleRecorder;
  }

  @Transactional
  public void settleCapturedPayment(
      UUID orderId,
      String paymentLinkId,
      String paymentId,
      long amountPaidInPaise,
      String currency) {
    settle(orderId, paymentLinkId, paymentId, amountPaidInPaise, currency);
  }

  @Transactional
  public void settleVerifiedCallback(UUID orderId, String paymentLinkId, String paymentId) {
    PaymentRecordEntity payment =
        paymentRecordRepository
            .findByOrder_Id(orderId)
            .orElseThrow(() -> new IllegalStateException("Order payment record is missing."));
    long expectedAmount = payment.getAmount().movePointRight(2).longValueExact();
    settle(orderId, paymentLinkId, paymentId, expectedAmount, payment.getCurrency());
  }

  private void settle(
      UUID orderId,
      String paymentLinkId,
      String paymentId,
      long amountPaidInPaise,
      String currency) {
    OrderEntity order = orderRepository.lockById(orderId).orElseThrow(OrderNotFoundException::new);
    PaymentRecordEntity payment =
        paymentRecordRepository
            .findByOrder_Id(orderId)
            .orElseThrow(() -> new IllegalStateException("Order payment record is missing."));
    if (!"RAZORPAY".equals(payment.getProvider())
        || !paymentLinkId.equals(payment.getProviderReference())) {
      throw new PaymentWebhookPayloadException();
    }
    if (payment.getStatus() == PaymentStatus.CAPTURED
        || payment.getStatus() == PaymentStatus.REFUND_REQUIRED) {
      return;
    }
    if (payment.getStatus() != PaymentStatus.PENDING
        && payment.getStatus() != PaymentStatus.FAILED) {
      return;
    }

    boolean amountMatches;
    try {
      amountMatches = payment.getAmount().movePointRight(2).longValueExact() == amountPaidInPaise;
    } catch (ArithmeticException exception) {
      amountMatches = false;
    }
    if (!amountMatches || !payment.getCurrency().equals(currency)) {
      requireRefundReview(order, payment, paymentId);
      return;
    }
    if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
      requireRefundReview(order, payment, paymentId);
      return;
    }

    boolean stockConsumed;
    try {
      stockConsumed = reservationService.consume(order.getInventoryReservationId());
    } catch (InventoryConflictException | InventoryReservationNotFoundException exception) {
      stockConsumed = false;
    }
    if (!stockConsumed) {
      requireRefundReview(order, payment, paymentId);
      return;
    }

    payment.markCaptured(paymentLinkId, paymentId);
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
  }

  private void requireRefundReview(
      OrderEntity order, PaymentRecordEntity payment, String paymentId) {
    payment.markRefundRequired(payment.getProviderReference(), paymentId);
    if (order.getStatus() == OrderStatus.PENDING_PAYMENT
        || order.getStatus() == OrderStatus.PAYMENT_FAILED) {
      OrderStatus previousStatus = order.getStatus();
      order.markPaymentReviewRequired();
      lifecycleRecorder.recordStatusChange(
          order,
          previousStatus,
          OrderStatus.PAYMENT_REVIEW,
          null,
          OrderStatusChangeSource.PAYMENT_PROVIDER);
    }
  }
}
