package com.example.shoppingcart.notifications;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class NotificationOutboxWorkerTest {
  @Mock private NotificationOutboxClaimService claimService;
  @Mock private NotificationOutboxCompletionService completionService;
  @Mock private NotificationEmailContentService contentService;
  @Mock private NotificationEmailSender emailSender;

  @InjectMocks private NotificationOutboxWorker worker;

  @Test
  void successfulDeliverySendsEmailBeforeAcknowledgingOutboxEvent() {
    UUID outboxId = UUID.randomUUID();
    NotificationDelivery delivery =
        new NotificationDelivery(outboxId, "ACCOUNT_REGISTERED", "USER", UUID.randomUUID());
    NotificationEmail email =
        new NotificationEmail("person@example.test", "Welcome", "Welcome to the store.");
    when(claimService.claimDue()).thenReturn(List.of(delivery));
    when(contentService.create(delivery)).thenReturn(Optional.of(email));

    assertEquals(1, worker.deliverBatch());

    InOrder order = inOrder(emailSender, completionService);
    order.verify(emailSender).send(email);
    order.verify(completionService).delivered(outboxId);
  }

  @Test
  void unavailableEmailContentIsSuppressedWithoutSending() {
    UUID outboxId = UUID.randomUUID();
    NotificationDelivery delivery =
        new NotificationDelivery(
            outboxId, "BACK_IN_STOCK", "BACK_IN_STOCK_REQUEST", UUID.randomUUID());
    when(claimService.claimDue()).thenReturn(List.of(delivery));
    when(contentService.create(delivery)).thenReturn(Optional.empty());

    assertEquals(1, worker.deliverBatch());

    verify(completionService).suppressed(outboxId);
    verifyNoInteractions(emailSender);
  }

  @Test
  void deliveryFailureUsesSafeErrorCodeAndRecordsRetry() {
    UUID outboxId = UUID.randomUUID();
    NotificationDelivery delivery =
        new NotificationDelivery(outboxId, "ACCOUNT_REGISTERED", "USER", UUID.randomUUID());
    NotificationEmail email =
        new NotificationEmail("person@example.test", "Welcome", "Welcome to the store.");
    when(claimService.claimDue()).thenReturn(List.of(delivery));
    when(contentService.create(delivery)).thenReturn(Optional.of(email));
    doThrow(new IllegalStateException("Sensitive recipient: person@example.test"))
        .when(emailSender)
        .send(email);

    assertEquals(1, worker.deliverBatch());

    verify(completionService).deliveryFailed(outboxId, "IllegalStateException");
  }
}
