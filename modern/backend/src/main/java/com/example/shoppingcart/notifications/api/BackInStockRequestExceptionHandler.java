package com.example.shoppingcart.notifications.api;

import com.example.shoppingcart.notifications.BackInStockProductUnavailableException;
import com.example.shoppingcart.notifications.BackInStockRequestNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice(assignableTypes = BackInStockRequestController.class)
public class BackInStockRequestExceptionHandler {
  @ExceptionHandler(BackInStockProductUnavailableException.class)
  public ProblemDetail productUnavailable(HttpServletRequest request) {
    return problem(
        HttpStatus.CONFLICT,
        "Product is not eligible for a back-in-stock alert",
        "Alerts can be registered for active products that are currently out of stock.",
        request);
  }

  @ExceptionHandler(BackInStockRequestNotFoundException.class)
  public ProblemDetail notFound(HttpServletRequest request) {
    return problem(
        HttpStatus.NOT_FOUND,
        "Back-in-stock request not found",
        "The back-in-stock request was not found.",
        request);
  }

  @ExceptionHandler(MethodArgumentTypeMismatchException.class)
  public ProblemDetail invalidParameter(HttpServletRequest request) {
    return problem(
        HttpStatus.BAD_REQUEST,
        "Invalid back-in-stock request",
        "One or more request parameters are invalid.",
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
