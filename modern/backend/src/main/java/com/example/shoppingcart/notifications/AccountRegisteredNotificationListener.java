package com.example.shoppingcart.notifications;

import com.example.shoppingcart.identity.AccountRegisteredEvent;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class AccountRegisteredNotificationListener {
  private final NotificationOutboxService outboxService;

  public AccountRegisteredNotificationListener(NotificationOutboxService outboxService) {
    this.outboxService = outboxService;
  }

  @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
  @Transactional(propagation = Propagation.MANDATORY)
  public void accountRegistered(AccountRegisteredEvent event) {
    outboxService.recordAccountRegistered(event.userId());
  }
}
