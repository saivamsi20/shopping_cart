package com.example.shoppingcart.orders.payment;

import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Service
@Profile("prod | razorpay")
public class RazorpayPaymentWebhookService {
  private static final int MAX_WEBHOOK_BYTES = 65_536;
  private final RazorpaySignatureVerifier signatureVerifier;
  private final PaymentWebhookEventRepository eventRepository;
  private final RazorpayPaymentSettlementService settlementService;
  private final ObjectMapper objectMapper;

  public RazorpayPaymentWebhookService(
      RazorpaySignatureVerifier signatureVerifier,
      PaymentWebhookEventRepository eventRepository,
      RazorpayPaymentSettlementService settlementService,
      ObjectMapper objectMapper) {
    this.signatureVerifier = signatureVerifier;
    this.eventRepository = eventRepository;
    this.settlementService = settlementService;
    this.objectMapper = objectMapper;
  }

  @Transactional
  public void receive(String eventId, String signature, byte[] rawBody) {
    if (eventId == null || eventId.isBlank() || eventId.length() > 200) {
      throw new PaymentWebhookPayloadException();
    }
    if (rawBody == null || rawBody.length == 0 || rawBody.length > MAX_WEBHOOK_BYTES) {
      throw new PaymentWebhookPayloadException();
    }
    if (!signatureVerifier.verifyWebhook(rawBody, signature)) {
      throw new PaymentWebhookSignatureException();
    }

    JsonNode root;
    try {
      root = objectMapper.readTree(rawBody);
    } catch (RuntimeException exception) {
      throw new PaymentWebhookPayloadException();
    }
    String eventType = root.path("event").asString("");
    if (eventType.isBlank()) throw new PaymentWebhookPayloadException();
    if (!eventRepository.insertIfAbsent(eventId, eventType)) return;
    if (!"payment_link.paid".equals(eventType)) return;

    JsonNode paymentLink = root.path("payload").path("payment_link").path("entity");
    String paymentLinkId = paymentLink.path("id").asString("");
    String referenceId = paymentLink.path("reference_id").asString("");
    String status = paymentLink.path("status").asString("");
    String currency = paymentLink.path("currency").asString("");
    long amountPaid = paymentLink.path("amount_paid").asLong(-1);
    String paymentId = paymentId(root, paymentLink);
    if (!"paid".equals(status)
        || paymentLinkId.isBlank()
        || paymentId.isBlank()
        || amountPaid < 0) {
      throw new PaymentWebhookPayloadException();
    }
    UUID orderId;
    try {
      orderId = UUID.fromString(referenceId);
    } catch (IllegalArgumentException exception) {
      throw new PaymentWebhookPayloadException();
    }
    settlementService.settleCapturedPayment(
        orderId, paymentLinkId, paymentId, amountPaid, currency);
  }

  private String paymentId(JsonNode root, JsonNode paymentLink) {
    String id = root.path("payload").path("payment").path("entity").path("id").asString("");
    if (!id.isBlank()) return id;
    JsonNode payments = paymentLink.path("payments");
    if (payments.isArray() && !payments.isEmpty()) {
      return payments.get(0).path("payment_id").asString("");
    }
    return "";
  }
}
