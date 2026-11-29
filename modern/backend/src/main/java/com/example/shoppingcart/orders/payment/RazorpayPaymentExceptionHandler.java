package com.example.shoppingcart.orders.payment;

import com.example.shoppingcart.orders.OrderNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice(
    assignableTypes = {
      RazorpayPaymentCallbackController.class,
      RazorpayPaymentWebhookController.class
    })
@Profile("prod | razorpay")
public class RazorpayPaymentExceptionHandler {
  @ExceptionHandler(PaymentWebhookSignatureException.class)
  public ProblemDetail invalidSignature(HttpServletRequest request) {
    return problem(
        HttpStatus.UNAUTHORIZED,
        "Invalid payment signature",
        "The payment notification could not be verified.",
        request);
  }

  @ExceptionHandler(PaymentWebhookPayloadException.class)
  public ProblemDetail invalidPayload(HttpServletRequest request) {
    return problem(
        HttpStatus.BAD_REQUEST,
        "Invalid payment notification",
        "The payment notification payload is invalid.",
        request);
  }

  @ExceptionHandler(OrderNotFoundException.class)
  public ProblemDetail orderNotFound(HttpServletRequest request) {
    return problem(
        HttpStatus.NOT_FOUND, "Order not found", "The referenced order was not found.", request);
  }

  private ProblemDetail problem(
      HttpStatus status, String title, String detail, HttpServletRequest request) {
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
    problem.setTitle(title);
    problem.setInstance(URI.create(request.getRequestURI()));
    return problem;
  }
}
