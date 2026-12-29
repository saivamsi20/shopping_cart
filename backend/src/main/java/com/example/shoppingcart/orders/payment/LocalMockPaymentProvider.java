package com.example.shoppingcart.orders.payment;

import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** Local deterministic payment stand-in. It makes no network calls and accepts no card data. */
@Component
@Profile("!prod & !razorpay")
public class LocalMockPaymentProvider implements PaymentProvider {
  private final boolean approvePayments;

  public LocalMockPaymentProvider(@Value("${app.payment.mock-outcome:SUCCESS}") String outcome) {
    this.approvePayments =
        switch (outcome.trim().toUpperCase(Locale.ROOT)) {
          case "SUCCESS" -> true;
          case "FAILURE" -> false;
          default ->
              throw new IllegalArgumentException(
                  "PAYMENT_MOCK_OUTCOME must be SUCCESS or FAILURE.");
        };
  }

  @Override
  public String providerCode() {
    return "LOCAL_MOCK";
  }

  @Override
  public PaymentOutcome process(PaymentCommand command) {
    return new PaymentOutcome(approvePayments, "local-mock-" + command.orderId());
  }
}
