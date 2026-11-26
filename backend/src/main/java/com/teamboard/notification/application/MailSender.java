package com.teamboard.notification.application;

/** Delivers email. Implemented by the SMTP adapter; Mailpit catches everything in development. */
public interface MailSender {

  /** Sends {@code mail}; throws if the mail server rejects it. */
  void send(OutgoingMail mail);
}
