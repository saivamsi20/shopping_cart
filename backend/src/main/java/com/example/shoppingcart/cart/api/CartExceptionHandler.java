package com.example.shoppingcart.cart.api;

import com.example.shoppingcart.cart.CartNotFoundException;
import com.example.shoppingcart.cart.CartProductNotFoundException;
import com.example.shoppingcart.cart.CartProductUnavailableException;
import com.example.shoppingcart.cart.CartStockConflictException;
import com.example.shoppingcart.cart.InvalidCartRequestException;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice(assignableTypes = CartController.class)
public class CartExceptionHandler {
  @ExceptionHandler({CartNotFoundException.class, CartProductNotFoundException.class})
  public ProblemDetail notFound(RuntimeException exception, HttpServletRequest request) {
    return problem(
        HttpStatus.NOT_FOUND, "Cart resource not found", exception.getMessage(), request);
  }

  @ExceptionHandler(CartProductUnavailableException.class)
  public ProblemDetail productUnavailable(
      CartProductUnavailableException exception, HttpServletRequest request) {
    return problem(HttpStatus.CONFLICT, "Product unavailable", exception.getMessage(), request);
  }

  @ExceptionHandler(CartStockConflictException.class)
  public ProblemDetail insufficientStock(
      CartStockConflictException exception, HttpServletRequest request) {
    ProblemDetail problem =
        problem(HttpStatus.CONFLICT, "Insufficient stock", exception.getMessage(), request);
    problem.setProperty("availableQuantity", exception.getAvailableQuantity());
    return problem;
  }

  @ExceptionHandler(InvalidCartRequestException.class)
  public ProblemDetail invalidRequest(
      InvalidCartRequestException exception, HttpServletRequest request) {
    return problem(HttpStatus.BAD_REQUEST, "Invalid cart request", exception.getMessage(), request);
  }

  private ProblemDetail problem(
      HttpStatus status, String title, String detail, HttpServletRequest request) {
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
    problem.setTitle(title);
    problem.setInstance(URI.create(request.getRequestURI()));
    return problem;
  }
}
