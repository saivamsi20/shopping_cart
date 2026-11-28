package com.example.shoppingcart.orders.api;

import java.util.List;
import org.springframework.data.domain.Page;

public record OrderPageResponse<T>(
    List<T> content, int page, int size, long totalElements, int totalPages, boolean hasNext) {
  public static <T> OrderPageResponse<T> from(Page<T> page) {
    return new OrderPageResponse<>(
        page.getContent(),
        page.getNumber(),
        page.getSize(),
        page.getTotalElements(),
        page.getTotalPages(),
        page.hasNext());
  }
}
