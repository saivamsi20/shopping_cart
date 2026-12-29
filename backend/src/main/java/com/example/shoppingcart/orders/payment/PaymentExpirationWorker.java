package com.example.shoppingcart.orders.payment;

import com.example.shoppingcart.inventory.InventoryReservationService;
import com.example.shoppingcart.orders.OrderEntity;
import com.example.shoppingcart.orders.OrderLifecycleRecorder;
import com.example.shoppingcart.orders.OrderRepository;
import com.example.shoppingcart.orders.OrderStatus;
import com.example.shoppingcart.orders.OrderStatusChangeSource;
import com.example.shoppingcart.orders.PaymentRecordEntity;
import com.example.shoppingcart.orders.PaymentRecordRepository;
import com.example.shoppingcart.orders.PaymentStatus;
import java.time.Instant;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile("prod | razorpay")
public class PaymentExpirationWorker {
  private final PaymentRecordRepository paymentRecordRepository;
  private final OrderRepository orderRepository;
  private final InventoryReservationService reservationService;
  private final OrderLifecycleRecorder lifecycleRecorder;

  public PaymentExpirationWorker(
      PaymentRecordRepository paymentRecordRepository,
      OrderRepository orderRepository,
      InventoryReservationService reservationService,
      OrderLifecycleRecorder lifecycleRecorder) {
    this.paymentRecordRepository = paymentRecordRepository;
    this.orderRepository = orderRepository;
    this.reservationService = reservationService;
    this.lifecycleRecorder = lifecycleRecorder;
  }

  @Scheduled(fixedDelayString = "${app.payment.expiration-cleanup-interval:30000}")
  @Transactional
  public void expirePendingPayments() {
    Instant now = Instant.now();
    var dueOrders =
        paymentRecordRepository.findExpiredPendingOrderIds(
            PaymentStatus.PENDING, now, PageRequest.of(0, 100));
    for (UUID orderId : dueOrders.getContent()) expire(orderId, now);
  }

  private void expire(UUID orderId, Instant now) {
    OrderEntity order = orderRepository.lockById(orderId).orElse(null);
    if (order == null) return;
    PaymentRecordEntity payment = paymentRecordRepository.findByOrder_Id(orderId).orElse(null);
    if (payment == null
        || payment.getStatus() != PaymentStatus.PENDING
        || payment.getExpiresAt() == null
        || payment.getExpiresAt().isAfter(now)) {
      return;
    }
    reservationService.release(order.getInventoryReservationId());
    payment.markFailed(null);
    if (order.getStatus() == OrderStatus.PENDING_PAYMENT) {
      order.markPaymentFailed();
      lifecycleRecorder.recordStatusChange(
          order,
          OrderStatus.PENDING_PAYMENT,
          OrderStatus.PAYMENT_FAILED,
          null,
          OrderStatusChangeSource.SYSTEM);
    }
  }
}
