package com.example.shoppingcart.identity.api;

import com.example.shoppingcart.identity.AccountNotFoundException;
import com.example.shoppingcart.identity.EmailAlreadyRegisteredException;
import com.example.shoppingcart.identity.InvalidCredentialsException;
import com.example.shoppingcart.identity.PasswordLengthException;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class IdentityExceptionHandler {
  @ExceptionHandler(EmailAlreadyRegisteredException.class)
  public ResponseEntity<ProblemDetail> emailAlreadyRegistered() {
    return problem(
        HttpStatus.CONFLICT,
        "Email already registered",
        "An account with that email already exists.");
  }

  @ExceptionHandler(InvalidCredentialsException.class)
  public ResponseEntity<ProblemDetail> invalidCredentials() {
    return problem(
        HttpStatus.UNAUTHORIZED, "Invalid credentials", "Email or password is incorrect.");
  }

  @ExceptionHandler(AccountNotFoundException.class)
  public ResponseEntity<ProblemDetail> accountNotFound() {
    return problem(HttpStatus.NOT_FOUND, "Account not found", "The account was not found.");
  }

  @ExceptionHandler(PasswordLengthException.class)
  public ResponseEntity<ProblemDetail> passwordTooLong() {
    return problem(
        HttpStatus.BAD_REQUEST,
        "Invalid password",
        "Password exceeds the maximum supported length.");
  }

  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ResponseEntity<ProblemDetail> invalidRequest(MethodArgumentNotValidException exception) {
    ProblemDetail problem =
        ProblemDetail.forStatusAndDetail(
            HttpStatus.BAD_REQUEST, "One or more request fields are invalid.");
    problem.setTitle("Invalid request");
    List<Map<String, String>> fieldErrors =
        exception.getBindingResult().getFieldErrors().stream()
            .map(error ->
                Map.of(
                    "field",
                    error.getField(),
                    "message",
                    error.getDefaultMessage() == null
                        ? "invalid value"
                        : error.getDefaultMessage()))
            .toList();
    problem.setProperty("errors", fieldErrors);
    return ResponseEntity.badRequest().body(problem);
  }

  @ExceptionHandler(HttpMessageNotReadableException.class)
  public ResponseEntity<ProblemDetail> malformedRequest() {
    return problem(HttpStatus.BAD_REQUEST, "Invalid request", "Request body is invalid.");
  }

  private ResponseEntity<ProblemDetail> problem(HttpStatus status, String title, String detail) {
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
    problem.setTitle(title);
    return ResponseEntity.status(status).body(problem);
  }
}
