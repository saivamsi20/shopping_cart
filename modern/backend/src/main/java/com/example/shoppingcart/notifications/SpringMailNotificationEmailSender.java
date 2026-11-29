package com.example.shoppingcart.notifications;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.notifications.email.enabled", havingValue = "true")
public class SpringMailNotificationEmailSender implements NotificationEmailSender {
  private final JavaMailSender mailSender;
  private final String fromAddress;

  public SpringMailNotificationEmailSender(
      JavaMailSender mailSender,
      @Value("${app.notifications.email.from:}") String fromAddress,
      @Value("${spring.mail.host:}") String mailHost) {
    if (mailHost.isBlank()) {
      throw new IllegalStateException(
          "SPRING_MAIL_HOST must be set when notification email delivery is enabled.");
    }
    if (fromAddress.isBlank()) {
      throw new IllegalStateException(
          "NOTIFICATION_EMAIL_FROM must be set when notification email delivery is enabled.");
    }
    this.mailSender = mailSender;
    this.fromAddress = fromAddress;
  }

  @Override
  public void send(NotificationEmail email) {
    SimpleMailMessage message = new SimpleMailMessage();
    message.setFrom(fromAddress);
    message.setTo(email.recipient());
    message.setSubject(email.subject());
    message.setText(email.body());
    mailSender.send(message);
  }
}
