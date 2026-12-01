package kz.shymkent.smartcity.notification.application;

import java.util.UUID;

/** Tells the owner about a change of sign-in data: PASSWORD, MFA, NEW_DEVICE. */
public record SecurityNotice(UUID userId, String kind) {
}
