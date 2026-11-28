package com.example.shoppingcart.catalog.api;

import com.example.shoppingcart.catalog.CatalogConflictException;
import com.example.shoppingcart.catalog.CatalogNotFoundException;
import com.example.shoppingcart.catalog.CatalogValidationException;
import com.example.shoppingcart.catalog.ProductImageStorageException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

@RestControllerAdvice(basePackageClasses = {CatalogController.class, AdminCatalogController.class})
public class CatalogExceptionHandler {
  @ExceptionHandler(CatalogNotFoundException.class)
  public ResponseEntity<ProblemDetail> resourceNotFound() {
    return problem(
        HttpStatus.NOT_FOUND, "Catalog resource not found", "The catalog resource was not found.");
  }

  @ExceptionHandler(CatalogConflictException.class)
  public ResponseEntity<ProblemDetail> conflict() {
    return problem(
        HttpStatus.CONFLICT,
        "Catalog conflict",
        "The catalog resource conflicts with existing data.");
  }

  @ExceptionHandler(CatalogValidationException.class)
  public ResponseEntity<ProblemDetail> invalidRequest(CatalogValidationException exception) {
    return problem(HttpStatus.BAD_REQUEST, "Invalid catalog request", exception.getMessage());
  }

  @ExceptionHandler(MethodArgumentTypeMismatchException.class)
  public ResponseEntity<ProblemDetail> invalidParameter() {
    return problem(
        HttpStatus.BAD_REQUEST,
        "Invalid catalog parameter",
        "One or more catalog parameters are invalid.");
  }

  @ExceptionHandler(MaxUploadSizeExceededException.class)
  public ResponseEntity<ProblemDetail> imageTooLarge() {
    return problem(
        HttpStatus.CONTENT_TOO_LARGE, "Image too large", "Product images must be 5 MB or smaller.");
  }

  @ExceptionHandler(ProductImageStorageException.class)
  public ResponseEntity<ProblemDetail> imageStorageUnavailable() {
    return problem(
        HttpStatus.INTERNAL_SERVER_ERROR,
        "Image storage unavailable",
        "The product image could not be processed.");
  }

  private ResponseEntity<ProblemDetail> problem(HttpStatus status, String title, String detail) {
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
    problem.setTitle(title);
    return ResponseEntity.status(status).body(problem);
  }
}
