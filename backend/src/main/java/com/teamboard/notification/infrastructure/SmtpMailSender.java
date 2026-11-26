package com.teamboard.notification.infrastructure;

import com.teamboard.notification.application.MailSender;
import com.teamboard.notification.application.NotificationProperties;
import com.teamboard.notification.application.OutgoingMail;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/** {@link MailSender} over SMTP ({@code spring.mail.*}). */
@Component
class SmtpMailSender implements MailSender {

  private final JavaMailSender javaMailSender;
  private final NotificationProperties properties;

  SmtpMailSender(JavaMailSender javaMailSender, NotificationProperties properties) {
    this.javaMailSender = javaMailSender;
    this.properties = properties;
  }

  @Override
  public void send(OutgoingMail mail) {
    SimpleMailMessage message = new SimpleMailMessage();
    message.setFrom(properties.fromAddress());
    message.setTo(mail.to());
    message.setSubject(mail.subject());
    message.setText(mail.body());
    javaMailSender.send(message);
  }
}
