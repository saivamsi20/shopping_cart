package com.example.shoppingcart.orders.api;

import com.example.shoppingcart.orders.InvalidOrderRequestException;
import com.example.shoppingcart.orders.InvalidOrderTransitionException;
import com.example.shoppingcart.orders.OrderNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice(assignableTypes = {OrderController.class, AdminOrderController.class})
public class OrderExceptionHandler {
  @ExceptionHandler(OrderNotFoundException.class)
  public ProblemDetail notFound(OrderNotFoundException exception, HttpServletRequest request) {
    return problem(HttpStatus.NOT_FOUND, "Order not found", exception.getMessage(), request);
  }

  @ExceptionHandler(InvalidOrderTransitionException.class)
  public ProblemDetail invalidTransition(
      InvalidOrderTransitionException exception, HttpServletRequest request) {
    return problem(
        HttpStatus.CONFLICT, "Invalid order transition", exception.getMessage(), request);
  }

  @ExceptionHandler(InvalidOrderRequestException.class)
  public ProblemDetail invalidRequest(
      InvalidOrderRequestException exception, HttpServletRequest request) {
    return problem(
        HttpStatus.BAD_REQUEST, "Invalid order request", exception.getMessage(), request);
  }

  @ExceptionHandler(MethodArgumentTypeMismatchException.class)
  public ProblemDetail invalidParameter(HttpServletRequest request) {
    return problem(
        HttpStatus.BAD_REQUEST,
        "Invalid order parameter",
        "One or more order parameters are invalid.",
        request);
  }

  private ProblemDetail problem(
      HttpStatus status, String title, String detail, HttpServletRequest request) {
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
    problem.setTitle(title);
    problem.setInstance(URI.create(request.getRequestURI()));
    return problem;
  }
}
