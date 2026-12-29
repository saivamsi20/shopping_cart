package com.example.shoppingcart.orders.payment;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

@RestController
@Profile("prod | razorpay")
public class RazorpayPaymentCallbackController {
  private final RazorpaySignatureVerifier signatureVerifier;
  private final RazorpayPaymentSettlementService settlementService;
  private final String frontendReturnUrl;

  public RazorpayPaymentCallbackController(
      RazorpaySignatureVerifier signatureVerifier,
      RazorpayPaymentSettlementService settlementService,
      @Value("${app.payment.razorpay.return-url}") String frontendReturnUrl) {
    this.signatureVerifier = signatureVerifier;
    this.settlementService = settlementService;
    this.frontendReturnUrl = frontendReturnUrl;
  }

  @GetMapping("/api/payments/razorpay/return")
  public void paymentReturn(
      @RequestParam("razorpay_payment_id") String paymentId,
      @RequestParam("razorpay_payment_link_id") String paymentLinkId,
      @RequestParam("razorpay_payment_link_reference_id") String referenceId,
      @RequestParam("razorpay_payment_link_status") String status,
      @RequestParam("razorpay_signature") String signature,
      HttpServletResponse response)
      throws IOException {
    if (!"paid".equals(status)
        || !signatureVerifier.verifyPaymentLinkCallback(
            paymentLinkId, referenceId, status, paymentId, signature)) {
      throw new PaymentWebhookSignatureException();
    }

    UUID orderId;
    try {
      orderId = UUID.fromString(referenceId);
    } catch (IllegalArgumentException exception) {
      throw new PaymentWebhookPayloadException();
    }
    settlementService.settleVerifiedCallback(orderId, paymentLinkId, paymentId);

    URI returnUri =
        UriComponentsBuilder.fromUriString(frontendReturnUrl)
            .queryParam("orderId", orderId)
            .build()
            .encode()
            .toUri();
    response.setStatus(HttpStatus.SEE_OTHER.value());
    response.setHeader("Location", returnUri.toString());
  }
}
