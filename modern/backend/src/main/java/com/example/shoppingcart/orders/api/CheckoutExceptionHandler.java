package com.example.shoppingcart.orders.api;

import com.example.shoppingcart.identity.AccountNotFoundException;
import com.example.shoppingcart.orders.CheckoutCartEmptyException;
import com.example.shoppingcart.orders.CheckoutConflictException;
import com.example.shoppingcart.orders.CheckoutProductNotFoundException;
import com.example.shoppingcart.orders.InvalidCheckoutRequestException;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice(assignableTypes = CheckoutController.class)
public class CheckoutExceptionHandler {
  @ExceptionHandler({AccountNotFoundException.class, CheckoutProductNotFoundException.class})
  public ProblemDetail notFound(RuntimeException exception, HttpServletRequest request) {
    return problem(
        HttpStatus.NOT_FOUND, "Checkout resource not found", exception.getMessage(), request);
  }

  @ExceptionHandler(CheckoutCartEmptyException.class)
  public ProblemDetail emptyCart(CheckoutCartEmptyException exception, HttpServletRequest request) {
    return problem(HttpStatus.CONFLICT, "Cart is empty", exception.getMessage(), request);
  }

  @ExceptionHandler(CheckoutConflictException.class)
  public ProblemDetail conflict(CheckoutConflictException exception, HttpServletRequest request) {
    return problem(HttpStatus.CONFLICT, "Checkout conflict", exception.getMessage(), request);
  }

  @ExceptionHandler(InvalidCheckoutRequestException.class)
  public ProblemDetail invalidRequest(
      InvalidCheckoutRequestException exception, HttpServletRequest request) {
    return problem(
        HttpStatus.BAD_REQUEST, "Invalid checkout request", exception.getMessage(), request);
  }

  private ProblemDetail problem(
      HttpStatus status, String title, String detail, HttpServletRequest request) {
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
    problem.setTitle(title);
    problem.setInstance(URI.create(request.getRequestURI()));
    return problem;
  }
}
