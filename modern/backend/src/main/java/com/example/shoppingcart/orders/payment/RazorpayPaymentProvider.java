package com.example.shoppingcart.orders.payment;

import java.math.BigDecimal;
import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;

@Component
@Profile("prod | razorpay")
public class RazorpayPaymentProvider implements PaymentProvider {
  private static final Duration MINIMUM_LINK_TTL = Duration.ofMinutes(15);
  private static final Duration INVENTORY_GRACE = Duration.ofMinutes(1);
  private final RestClient restClient;
  private final String keyId;
  private final String keySecret;
  private final Duration paymentLinkTtl;
  private final String callbackUrl;
  private final Clock clock;

  @Autowired
  public RazorpayPaymentProvider(
      RestClient razorpayRestClient,
      @Value("${app.payment.razorpay.key-id}") String keyId,
      @Value("${app.payment.razorpay.key-secret}") String keySecret,
      @Value("${app.payment.razorpay.payment-link-ttl:PT20M}") Duration paymentLinkTtl,
      @Value("${app.payment.razorpay.callback-url}") String callbackUrl) {
    this(razorpayRestClient, keyId, keySecret, paymentLinkTtl, callbackUrl, Clock.systemUTC());
  }

  RazorpayPaymentProvider(
      RestClient razorpayRestClient,
      String keyId,
      String keySecret,
      Duration paymentLinkTtl,
      String callbackUrl,
      Clock clock) {
    if (keyId == null || keyId.isBlank() || keySecret == null || keySecret.isBlank()) {
      throw new IllegalStateException("Razorpay API credentials must be configured.");
    }
    if (paymentLinkTtl.compareTo(MINIMUM_LINK_TTL) < 0) {
      throw new IllegalStateException(
          "Razorpay payment links must remain valid for at least 15 minutes.");
    }
    requireHttpsUrl(callbackUrl);
    this.restClient = razorpayRestClient;
    this.keyId = keyId;
    this.keySecret = keySecret;
    this.paymentLinkTtl = paymentLinkTtl;
    this.callbackUrl = callbackUrl;
    this.clock = clock;
  }

  @Override
  public String providerCode() {
    return "RAZORPAY";
  }

  @Override
  public boolean supportsCurrency(String currency) {
    return "INR".equals(currency);
  }

  public String keyId() {
    return keyId;
  }

  @Override
  public PaymentOutcome process(PaymentCommand command) {
    if (!supportsCurrency(command.currency())) {
      throw new PaymentProviderUnavailableException();
    }
    long amountInPaise = amountInPaise(command.amount());
    PaymentOutcome existingLink = findExistingLink(command, amountInPaise);
    if (existingLink != null) return existingLink;

    Instant expiresAt = clock.instant().plus(paymentLinkTtl);
    if (command.reservationExpiresAt() == null
        || !expiresAt.isBefore(command.reservationExpiresAt().minus(INVENTORY_GRACE))) {
      throw new PaymentProviderUnavailableException();
    }

    Map<String, Object> payload =
        Map.of(
            "amount",
            amountInPaise,
            "currency",
            "INR",
            "accept_partial",
            false,
            "expire_by",
            expiresAt.getEpochSecond(),
            "reference_id",
            command.orderId().toString(),
            "description",
            "Shopping cart order " + command.orderId().toString().substring(0, 8),
            "notify",
            Map.of("sms", false, "email", false),
            "reminder_enable",
            false,
            "callback_url",
            callbackUrl,
            "callback_method",
            "get");
    JsonNode response;
    try {
      response =
          restClient.post().uri("/payment_links").body(payload).retrieve().body(JsonNode.class);
    } catch (RestClientException exception) {
      return recoverExistingLink(command, amountInPaise);
    }
    if (response == null) return recoverExistingLink(command, amountInPaise);
    return outcomeFromLink(response, command, amountInPaise, expiresAt, false);
  }

  private PaymentOutcome findExistingLink(PaymentCommand command, long expectedAmount) {
    JsonNode response;
    try {
      response =
          restClient
              .get()
              .uri("/payment_links?reference_id={referenceId}", command.orderId().toString())
              .retrieve()
              .body(JsonNode.class);
    } catch (RestClientException exception) {
      throw new PaymentProviderUnavailableException();
    }
    if (response == null) throw new PaymentProviderUnavailableException();
    JsonNode links = response.path("payment_links");
    if (!links.isArray()) throw new PaymentProviderUnavailableException();

    JsonNode match = null;
    for (JsonNode link : links) {
      if (command.orderId().toString().equals(link.path("reference_id").asString(""))) {
        if (match != null) throw new PaymentProviderUnavailableException();
        match = link;
      }
    }
    return match == null ? null : outcomeFromLink(match, command, expectedAmount, null, true);
  }

  private PaymentOutcome recoverExistingLink(PaymentCommand command, long expectedAmount) {
    PaymentOutcome existingLink = findExistingLink(command, expectedAmount);
    if (existingLink == null) throw new PaymentProviderUnavailableException();
    return existingLink;
  }

  private PaymentOutcome outcomeFromLink(
      JsonNode link,
      PaymentCommand command,
      long expectedAmount,
      Instant requestedExpiry,
      boolean requireProviderExpiry) {
    String id = link.path("id").asString("");
    String shortUrl = link.path("short_url").asString("");
    String referenceId = link.path("reference_id").asString("");
    String currency = link.path("currency").asString("");
    String status = link.path("status").asString("");
    if (id.isBlank()
        || !command.orderId().toString().equals(referenceId)
        || !"INR".equals(currency)
        || link.path("amount").asLong(-1) != expectedAmount
        || link.path("accept_partial").asBoolean(true)) {
      throw new PaymentProviderUnavailableException();
    }

    if ("paid".equals(status)) {
      long amountPaid = link.path("amount_paid").asLong(-1);
      String paymentId = capturedPaymentId(link.path("payments"));
      if (amountPaid != expectedAmount || paymentId.isBlank()) {
        throw new PaymentProviderUnavailableException();
      }
      return new PaymentOutcome(true, id, paymentId, null, null);
    }
    if ("expired".equals(status) || "cancelled".equals(status)) {
      return new PaymentOutcome(false, id);
    }
    if (!"created".equals(status) || shortUrl.isBlank() || !isHttpsUrl(shortUrl)) {
      throw new PaymentProviderUnavailableException();
    }

    Instant expiresAt = requestedExpiry;
    if (requireProviderExpiry) {
      long expireBy = link.path("expire_by").asLong(0);
      if (expireBy <= 0) throw new PaymentProviderUnavailableException();
      expiresAt = Instant.ofEpochSecond(expireBy);
    }
    if (expiresAt == null
        || !expiresAt.isAfter(clock.instant())
        || command.reservationExpiresAt() == null
        || !expiresAt.isBefore(command.reservationExpiresAt().minus(INVENTORY_GRACE))) {
      throw new PaymentProviderUnavailableException();
    }
    return PaymentOutcome.checkoutLink(id, shortUrl, expiresAt);
  }

  private String capturedPaymentId(JsonNode payments) {
    if (!payments.isArray()) return "";
    for (JsonNode payment : payments) {
      if ("captured".equals(payment.path("status").asString(""))) {
        String paymentId = payment.path("payment_id").asString("");
        if (!paymentId.isBlank()) return paymentId;
      }
    }
    return "";
  }

  private long amountInPaise(BigDecimal amount) {
    try {
      long minorUnits = amount.movePointRight(2).longValueExact();
      if (minorUnits < 100) {
        throw new PaymentProviderUnavailableException();
      }
      return minorUnits;
    } catch (ArithmeticException exception) {
      throw new PaymentProviderUnavailableException();
    }
  }

  private static void requireHttpsUrl(String value) {
    if (!isHttpsUrl(value) && !isLocalHttpUrl(value)) {
      throw new IllegalStateException(
          "Razorpay callback URL must use HTTPS or local HTTP for development.");
    }
  }

  private static boolean isHttpsUrl(String value) {
    try {
      URI uri = URI.create(value);
      return "https".equalsIgnoreCase(uri.getScheme()) && uri.getHost() != null;
    } catch (IllegalArgumentException exception) {
      return false;
    }
  }

  private static boolean isLocalHttpUrl(String value) {
    try {
      URI uri = URI.create(value);
      return "http".equalsIgnoreCase(uri.getScheme())
          && ("localhost".equalsIgnoreCase(uri.getHost()) || "127.0.0.1".equals(uri.getHost()));
    } catch (IllegalArgumentException exception) {
      return false;
    }
  }
}
