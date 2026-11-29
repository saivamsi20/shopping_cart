package com.example.shoppingcart.orders.payment;

import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("prod | razorpay")
public class RazorpayPaymentWebhookController {
  private final RazorpayPaymentWebhookService webhookService;

  public RazorpayPaymentWebhookController(RazorpayPaymentWebhookService webhookService) {
    this.webhookService = webhookService;
  }

  @PostMapping("/api/webhooks/razorpay")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void webhook(
      @RequestHeader("X-Razorpay-Event-Id") String eventId,
      @RequestHeader("X-Razorpay-Signature") String signature,
      @RequestBody byte[] rawBody) {
    webhookService.receive(eventId, signature, rawBody);
  }
}
