package com.example.shoppingcart.orders.payment;

import java.time.Instant;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class PaymentWebhookEventRepository {
  private final JdbcTemplate jdbcTemplate;

  public PaymentWebhookEventRepository(JdbcTemplate jdbcTemplate) {
    this.jdbcTemplate = jdbcTemplate;
  }

  public boolean insertIfAbsent(String eventId, String eventType) {
    return jdbcTemplate.update(
            "INSERT INTO payment_webhook_events (event_id, provider, event_type, received_at) "
                + "VALUES (?, 'RAZORPAY', ?, ?) ON CONFLICT (event_id) DO NOTHING",
            eventId,
            eventType,
            Instant.now())
        == 1;
  }
}
