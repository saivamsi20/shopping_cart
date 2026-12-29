package com.example.shoppingcart.orders.payment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class RazorpayPaymentProviderTest {
  private static final String API_BASE_URL = "https://api.razorpay.test/v1";
  private static final Instant NOW = Instant.parse("2026-11-29T00:00:00Z");
  private static final UUID ORDER_ID = UUID.fromString("20000000-0000-0000-0000-000000000001");
  private static final Instant LINK_EXPIRY = NOW.plus(Duration.ofMinutes(20));

  @Test
  void createsInrPaymentLinkUsingServerAmountInPaise() {
    RestClient.Builder builder = RestClient.builder().baseUrl(API_BASE_URL);
    MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    RazorpayPaymentProvider provider = provider(builder.build());

    server
        .expect(requestTo(API_BASE_URL + "/payment_links?reference_id=" + ORDER_ID))
        .andExpect(method(HttpMethod.GET))
        .andRespond(withSuccess("{\"payment_links\":[]}", MediaType.APPLICATION_JSON));
    server
        .expect(requestTo(API_BASE_URL + "/payment_links"))
        .andExpect(method(HttpMethod.POST))
        .andExpect(jsonPath("$.amount").value(549900))
        .andExpect(jsonPath("$.currency").value("INR"))
        .andExpect(jsonPath("$.accept_partial").value(false))
        .andExpect(jsonPath("$.reference_id").value(ORDER_ID.toString()))
        .andExpect(jsonPath("$.notify.sms").value(false))
        .andExpect(jsonPath("$.notify.email").value(false))
        .andExpect(jsonPath("$.reminder_enable").value(false))
        .andExpect(jsonPath("$.callback_method").value("get"))
        .andRespond(withSuccess(createdLink(), MediaType.APPLICATION_JSON));

    PaymentOutcome outcome = provider.process(command());

    assertFalse(outcome.approved());
    assertEquals("plink_test", outcome.providerReference());
    assertEquals("https://rzp.io/i/test-link", outcome.checkoutUrl());
    assertEquals(LINK_EXPIRY, outcome.checkoutExpiresAt());
    server.verify();
  }

  @Test
  void recoversExistingLinkWhenCreateResponseWasLost() {
    RestClient.Builder builder = RestClient.builder().baseUrl(API_BASE_URL);
    MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    RazorpayPaymentProvider provider = provider(builder.build());

    server
        .expect(requestTo(API_BASE_URL + "/payment_links?reference_id=" + ORDER_ID))
        .andRespond(withSuccess("{\"payment_links\":[]}", MediaType.APPLICATION_JSON));
    server
        .expect(requestTo(API_BASE_URL + "/payment_links"))
        .andExpect(method(HttpMethod.POST))
        .andRespond(withStatus(HttpStatus.BAD_GATEWAY));
    server
        .expect(requestTo(API_BASE_URL + "/payment_links?reference_id=" + ORDER_ID))
        .andRespond(
            withSuccess("{\"payment_links\":[" + createdLink() + "]}", MediaType.APPLICATION_JSON));

    PaymentOutcome outcome = provider.process(command());

    assertTrue(outcome.checkoutUrl().startsWith("https://rzp.io/"));
    assertEquals("plink_test", outcome.providerReference());
    assertEquals(LINK_EXPIRY, outcome.checkoutExpiresAt());
    server.verify();
  }

  @Test
  void recoversPaidLinkWithCapturedPaymentDetails() {
    RestClient.Builder builder = RestClient.builder().baseUrl(API_BASE_URL);
    MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    RazorpayPaymentProvider provider = provider(builder.build());

    server
        .expect(requestTo(API_BASE_URL + "/payment_links?reference_id=" + ORDER_ID))
        .andRespond(
            withSuccess(
                """
                {"payment_links":[{
                  "id":"plink_test",
                  "reference_id":"20000000-0000-0000-0000-000000000001",
                  "amount":549900,
                  "amount_paid":549900,
                  "currency":"INR",
                  "accept_partial":false,
                  "status":"paid",
                  "payments":[{"payment_id":"pay_test","status":"captured"}]
                }]}
                """,
                MediaType.APPLICATION_JSON));

    PaymentOutcome outcome = provider.process(command());

    assertTrue(outcome.approved());
    assertEquals("plink_test", outcome.providerReference());
    assertEquals("pay_test", outcome.providerPaymentId());
    server.verify();
  }

  private RazorpayPaymentProvider provider(RestClient restClient) {
    return new RazorpayPaymentProvider(
        restClient,
        "rzp_test_key",
        "test-secret",
        Duration.ofMinutes(20),
        "https://shop.example.test/api/payments/razorpay/return",
        Clock.fixed(NOW, ZoneOffset.UTC));
  }

  private PaymentCommand command() {
    return new PaymentCommand(
        ORDER_ID,
        ORDER_ID.toString(),
        new BigDecimal("5499.00"),
        "INR",
        NOW.plus(Duration.ofMinutes(30)));
  }

  private String createdLink() {
    return """
    {
      "id": "plink_test",
      "short_url": "https://rzp.io/i/test-link",
      "reference_id": "20000000-0000-0000-0000-000000000001",
      "amount": 549900,
      "currency": "INR",
      "accept_partial": false,
      "status": "created",
      "expire_by": %d
    }
    """
        .formatted(LINK_EXPIRY.getEpochSecond());
  }
}
