package com.example.shoppingcart.orders.payment;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("prod | razorpay")
public class RazorpaySignatureVerifier {
  private final String apiSecret;
  private final String webhookSecret;

  public RazorpaySignatureVerifier(
      @Value("${app.payment.razorpay.key-secret}") String apiSecret,
      @Value("${app.payment.razorpay.webhook-secret}") String webhookSecret) {
    if (apiSecret == null
        || apiSecret.isBlank()
        || webhookSecret == null
        || webhookSecret.isBlank()) {
      throw new IllegalStateException("Razorpay API and webhook secrets must be configured.");
    }
    this.apiSecret = apiSecret;
    this.webhookSecret = webhookSecret;
  }

  public boolean verifyPaymentLinkCallback(
      String paymentLinkId, String referenceId, String status, String paymentId, String signature) {
    String payload = paymentLinkId + "|" + referenceId + "|" + status + "|" + paymentId;
    return verifyHexSignature(apiSecret, payload.getBytes(StandardCharsets.UTF_8), signature);
  }

  public boolean verifyWebhook(byte[] rawBody, String signature) {
    return verifyHexSignature(webhookSecret, rawBody, signature);
  }

  private boolean verifyHexSignature(String secret, byte[] payload, String signature) {
    if (signature == null || signature.isBlank()) return false;
    try {
      Mac mac = Mac.getInstance("HmacSHA256");
      mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
      byte[] expected = mac.doFinal(payload);
      byte[] received = HexFormat.of().parseHex(signature);
      return MessageDigest.isEqual(expected, received);
    } catch (IllegalArgumentException | GeneralSecurityException exception) {
      return false;
    }
  }
}
