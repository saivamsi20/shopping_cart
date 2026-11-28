package com.example.shoppingcart.orders.api;

import com.example.shoppingcart.orders.OrderStatus;
import com.example.shoppingcart.orders.PaymentStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record OrderDetailResponse(
    UUID orderId,
    OrderStatus orderStatus,
    PaymentStatus paymentStatus,
    BigDecimal subtotal,
    BigDecimal shippingAmount,
    BigDecimal totalAmount,
    String currency,
    OrderShippingAddressResponse shippingAddress,
    List<OrderLineResponse> items,
    List<OrderStatusHistoryResponse> statusHistory,
    Instant createdAt,
    Instant updatedAt) {}
