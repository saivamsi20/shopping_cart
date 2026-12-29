package com.example.shoppingcart.orders;

import com.example.shoppingcart.orders.api.OrderDetailResponse;
import com.example.shoppingcart.orders.api.OrderLineResponse;
import com.example.shoppingcart.orders.api.OrderPageResponse;
import com.example.shoppingcart.orders.api.OrderShippingAddressResponse;
import com.example.shoppingcart.orders.api.OrderStatusHistoryResponse;
import com.example.shoppingcart.orders.api.OrderSummaryResponse;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderService {
  private static final int MAX_PAGE_SIZE = 100;

  private final OrderRepository orderRepository;
  private final OrderItemRepository orderItemRepository;
  private final PaymentRecordRepository paymentRecordRepository;
  private final OrderStatusHistoryRepository historyRepository;
  private final OrderLifecycleRecorder lifecycleRecorder;

  public OrderService(
      OrderRepository orderRepository,
      OrderItemRepository orderItemRepository,
      PaymentRecordRepository paymentRecordRepository,
      OrderStatusHistoryRepository historyRepository,
      OrderLifecycleRecorder lifecycleRecorder) {
    this.orderRepository = orderRepository;
    this.orderItemRepository = orderItemRepository;
    this.paymentRecordRepository = paymentRecordRepository;
    this.historyRepository = historyRepository;
    this.lifecycleRecorder = lifecycleRecorder;
  }

  @Transactional(readOnly = true)
  public OrderPageResponse<OrderSummaryResponse> customerOrders(UUID userId, int page, int size) {
    validatePage(page, size);
    return summaries(orderRepository.findAllByUser_Id(userId, pageRequest(page, size)));
  }

  @Transactional(readOnly = true)
  public OrderDetailResponse customerOrder(UUID userId, UUID orderId) {
    OrderEntity order =
        orderRepository
            .findByIdAndUser_Id(orderId, userId)
            .orElseThrow(OrderNotFoundException::new);
    return detail(order);
  }

  @Transactional(readOnly = true)
  public OrderPageResponse<OrderSummaryResponse> adminOrders(
      OrderStatus status, int page, int size) {
    validatePage(page, size);
    Pageable pageable = pageRequest(page, size);
    Page<OrderEntity> orders =
        status == null
            ? orderRepository.findAll(pageable)
            : orderRepository.findAllByStatus(status, pageable);
    return summaries(orders);
  }

  @Transactional(readOnly = true)
  public OrderDetailResponse adminOrder(UUID orderId) {
    OrderEntity order = orderRepository.findById(orderId).orElseThrow(OrderNotFoundException::new);
    return detail(order);
  }

  @Transactional
  public OrderDetailResponse updateStatus(UUID orderId, UUID adminUserId, OrderStatus status) {
    OrderEntity order = orderRepository.lockById(orderId).orElseThrow(OrderNotFoundException::new);
    OrderStatus previousStatus = order.advanceTo(status);
    lifecycleRecorder.recordStatusChange(
        order, previousStatus, status, adminUserId, OrderStatusChangeSource.ADMIN);
    orderRepository.flush();
    return detail(order);
  }

  private OrderPageResponse<OrderSummaryResponse> summaries(Page<OrderEntity> orders) {
    List<UUID> orderIds = orders.getContent().stream().map(OrderEntity::getId).toList();
    if (orderIds.isEmpty()) {
      return OrderPageResponse.from(orders.map(order -> toSummary(order, null, 0)));
    }
    Map<UUID, PaymentRecordEntity> payments =
        paymentRecordRepository.findAllByOrder_IdIn(orderIds).stream()
            .collect(Collectors.toMap(payment -> payment.getOrder().getId(), Function.identity()));
    Map<UUID, Long> itemCounts =
        orderItemRepository.findAllByOrder_IdIn(orderIds).stream()
            .collect(Collectors.groupingBy(item -> item.getOrder().getId(), Collectors.counting()));
    return OrderPageResponse.from(
        orders.map(order ->
            toSummary(
                order,
                payments.get(order.getId()),
                itemCounts.getOrDefault(order.getId(), 0L).intValue())));
  }

  private OrderSummaryResponse toSummary(
      OrderEntity order, PaymentRecordEntity payment, int itemCount) {
    return new OrderSummaryResponse(
        order.getId(),
        order.getStatus(),
        payment == null ? PaymentStatus.PENDING : payment.getStatus(),
        order.getTotalAmount(),
        order.getCurrency(),
        itemCount,
        order.getCreatedAt(),
        order.getUpdatedAt());
  }

  private OrderDetailResponse detail(OrderEntity order) {
    PaymentRecordEntity payment =
        paymentRecordRepository
            .findByOrder_Id(order.getId())
            .orElseThrow(() -> new IllegalStateException("Order payment record is missing."));
    List<OrderLineResponse> items =
        orderItemRepository.findAllByOrder_IdOrderByCreatedAtAsc(order.getId()).stream()
            .map(item ->
                new OrderLineResponse(
                    item.getProductId(),
                    item.getProductName(),
                    item.getSku(),
                    item.getQuantity(),
                    item.getUnitPrice(),
                    item.getLineTotal()))
            .toList();
    List<OrderStatusHistoryResponse> history =
        historyRepository.findAllByOrder_IdOrderByCreatedAtAsc(order.getId()).stream()
            .map(change ->
                new OrderStatusHistoryResponse(
                    change.getFromStatus(),
                    change.getToStatus(),
                    change.getChangeSource(),
                    change.getCreatedAt()))
            .toList();
    return new OrderDetailResponse(
        order.getId(),
        order.getStatus(),
        payment.getStatus(),
        order.getSubtotal(),
        order.getShippingAmount(),
        order.getTotalAmount(),
        order.getCurrency(),
        new OrderShippingAddressResponse(
            order.getShippingRecipient(),
            order.getShippingAddressLine1(),
            order.getShippingAddressLine2(),
            order.getShippingCity(),
            order.getShippingRegion(),
            order.getShippingPostalCode(),
            order.getShippingCountryCode()),
        items,
        history,
        order.getCreatedAt(),
        order.getUpdatedAt());
  }

  private Pageable pageRequest(int page, int size) {
    return PageRequest.of(
        page,
        size,
        Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.ASC, "id")));
  }

  private void validatePage(int page, int size) {
    if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
      throw new InvalidOrderRequestException(
          "Page must be non-negative and size must be 1 to 100.");
    }
  }
}
