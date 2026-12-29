package com.example.shoppingcart.inventory.api;

import com.example.shoppingcart.inventory.InsufficientStockException;
import com.example.shoppingcart.inventory.InvalidInventoryRequestException;
import com.example.shoppingcart.inventory.InventoryConflictException;
import com.example.shoppingcart.inventory.InventoryNotFoundException;
import com.example.shoppingcart.inventory.InventoryReservationNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice(assignableTypes = AdminInventoryController.class)
public class InventoryExceptionHandler {
  @ExceptionHandler({InventoryNotFoundException.class, InventoryReservationNotFoundException.class})
  public ProblemDetail notFound(RuntimeException exception, HttpServletRequest request) {
    return problem(HttpStatus.NOT_FOUND, "Inventory not found", exception.getMessage(), request);
  }

  @ExceptionHandler({InventoryConflictException.class, InsufficientStockException.class})
  public ProblemDetail conflict(RuntimeException exception, HttpServletRequest request) {
    return problem(HttpStatus.CONFLICT, "Inventory conflict", exception.getMessage(), request);
  }

  @ExceptionHandler(InvalidInventoryRequestException.class)
  public ProblemDetail invalidRequest(
      InvalidInventoryRequestException exception, HttpServletRequest request) {
    return problem(
        HttpStatus.BAD_REQUEST, "Invalid inventory request", exception.getMessage(), request);
  }

  private ProblemDetail problem(
      HttpStatus status, String title, String detail, HttpServletRequest request) {
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
    problem.setTitle(title);
    problem.setInstance(URI.create(request.getRequestURI()));
    return problem;
  }
}
