package com.example.shoppingcart.orders;

import com.example.shoppingcart.orders.api.CheckoutRequest;
import com.example.shoppingcart.orders.api.CheckoutResponse;
import com.example.shoppingcart.orders.payment.PaymentOutcome;
import com.example.shoppingcart.orders.payment.PaymentProvider;
import com.example.shoppingcart.orders.payment.PaymentProviderUnavailableException;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Coordinates committed checkout state with the external payment provider. */
@Service
public class CheckoutPaymentService {
  private final CheckoutService checkoutService;
  private final PaymentProvider paymentProvider;

  public CheckoutPaymentService(CheckoutService checkoutService, PaymentProvider paymentProvider) {
    this.checkoutService = checkoutService;
    this.paymentProvider = paymentProvider;
  }

  public CheckoutResponse checkout(UUID userId, String idempotencyKey, CheckoutRequest request) {
    CheckoutResponse prepared = checkoutService.checkout(userId, idempotencyKey, request);
    if (prepared.paymentStatus() != PaymentStatus.PENDING || prepared.checkoutUrl() != null) {
      return prepared;
    }

    var command = checkoutService.paymentCommand(userId, prepared.orderId());
    if (command == null) {
      return checkoutService.checkout(userId, idempotencyKey, request);
    }
    PaymentOutcome outcome;
    try {
      outcome = paymentProvider.process(command);
    } catch (PaymentProviderUnavailableException exception) {
      throw exception;
    } catch (RuntimeException exception) {
      throw new PaymentProviderUnavailableException();
    }
    return checkoutService.recordPaymentOutcome(prepared.orderId(), outcome);
  }
}
