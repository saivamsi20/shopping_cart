package com.example.shoppingcart.orders.payment;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;

class RazorpaySignatureVerifierTest {
  private final RazorpaySignatureVerifier verifier =
      new RazorpaySignatureVerifier("test-api-secret", "test-webhook-secret");

  @Test
  void verifiesPaymentLinkCallbackFromServerOwnedOrderValues() throws Exception {
    String payload = "plink_test|20000000-0000-0000-0000-000000000001|paid|pay_test";
    String signature = hmac("test-api-secret", payload.getBytes(StandardCharsets.UTF_8));

    assertTrue(
        verifier.verifyPaymentLinkCallback(
            "plink_test", "20000000-0000-0000-0000-000000000001", "paid", "pay_test", signature));
    assertFalse(
        verifier.verifyPaymentLinkCallback(
            "plink_other", "20000000-0000-0000-0000-000000000001", "paid", "pay_test", signature));
  }

  @Test
  void verifiesWebhookUsingRawBodyAndSeparateSecret() throws Exception {
    byte[] body = "{\"event\":\"payment_link.paid\"}".getBytes(StandardCharsets.UTF_8);
    String signature = hmac("test-webhook-secret", body);

    assertTrue(verifier.verifyWebhook(body, signature));
    assertFalse(
        verifier.verifyWebhook(
            "{ \"event\": \"payment_link.paid\" }".getBytes(StandardCharsets.UTF_8), signature));
  }

  private String hmac(String secret, byte[] payload) throws Exception {
    Mac mac = Mac.getInstance("HmacSHA256");
    mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
    return HexFormat.of().formatHex(mac.doFinal(payload));
  }
}
