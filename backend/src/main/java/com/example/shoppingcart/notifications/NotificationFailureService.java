package com.example.shoppingcart.notifications;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationFailureService {
  private final NotificationOutboxRepository outboxRepository;

  public NotificationFailureService(NotificationOutboxRepository outboxRepository) {
    this.outboxRepository = outboxRepository;
  }

  @Transactional(readOnly = true)
  public NotificationFailurePage listFailed(int page, int size) {
    if (page < 0 || size < 1 || size > 100) {
      throw new InvalidNotificationPageException();
    }
    var result =
        outboxRepository.findAllByStatusOrderByCreatedAtDesc(
            NotificationOutboxStatus.FAILED,
            PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt", "id")));
    return new NotificationFailurePage(
        result.getContent().stream().map(NotificationFailureResponse::from).toList(),
        result.getNumber(),
        result.getSize(),
        result.getTotalElements(),
        result.getTotalPages());
  }
}
