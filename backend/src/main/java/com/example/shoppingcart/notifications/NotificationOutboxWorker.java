package com.example.shoppingcart.notifications;

import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.notifications.email.enabled", havingValue = "true")
public class NotificationOutboxWorker {
  private static final Logger LOGGER = LoggerFactory.getLogger(NotificationOutboxWorker.class);

  private final NotificationOutboxClaimService claimService;
  private final NotificationOutboxCompletionService completionService;
  private final NotificationEmailContentService contentService;
  private final NotificationEmailSender emailSender;

  public NotificationOutboxWorker(
      NotificationOutboxClaimService claimService,
      NotificationOutboxCompletionService completionService,
      NotificationEmailContentService contentService,
      NotificationEmailSender emailSender) {
    this.claimService = claimService;
    this.completionService = completionService;
    this.contentService = contentService;
    this.emailSender = emailSender;
  }

  @Scheduled(fixedDelayString = "${app.notifications.outbox.poll-interval:5000}")
  public void poll() {
    deliverBatch();
  }

  public int deliverBatch() {
    List<NotificationDelivery> due = claimService.claimDue();
    for (NotificationDelivery delivery : due) {
      try {
        Optional<NotificationEmail> email = contentService.create(delivery);
        if (email.isPresent()) {
          emailSender.send(email.get());
          completionService.delivered(delivery.id());
        } else {
          completionService.suppressed(delivery.id());
        }
      } catch (RuntimeException exception) {
        String errorCode = exception.getClass().getSimpleName();
        LOGGER.warn(
            "Notification delivery failed: id={} eventType={} errorType={}",
            delivery.id(),
            delivery.eventType(),
            errorCode);
        completionService.deliveryFailed(delivery.id(), errorCode);
      }
    }
    return due.size();
  }
}
