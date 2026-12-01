package kz.almaty.smartcity.notification.application;

/** Internal event, never serialized to API or written to logs. */
public record SendPasswordResetMail(String recipient, String token) {}
