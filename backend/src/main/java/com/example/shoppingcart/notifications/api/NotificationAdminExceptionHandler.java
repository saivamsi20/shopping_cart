package com.example.shoppingcart.notifications.api;

import com.example.shoppingcart.notifications.InvalidNotificationPageException;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice(assignableTypes = NotificationAdminController.class)
public class NotificationAdminExceptionHandler {
  @ExceptionHandler({
    InvalidNotificationPageException.class,
    MethodArgumentTypeMismatchException.class
  })
  public ProblemDetail invalidRequest(HttpServletRequest request) {
    ProblemDetail problem =
        ProblemDetail.forStatusAndDetail(
            HttpStatus.BAD_REQUEST, "Use a non-negative page and a page size from 1 to 100.");
    problem.setTitle("Invalid notification page");
    problem.setInstance(URI.create(request.getRequestURI()));
    return problem;
  }
}
