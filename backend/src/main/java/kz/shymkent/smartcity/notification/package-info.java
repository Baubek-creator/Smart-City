/**
 * Phase 12 — Notifications.
 *
 * <p>Multi-channel, localized notification dispatch via in-process domain events — no message broker (see shared.event package docs for the AFTER_COMMIT convention this depends on).
 *
 * <p><b>Status: not yet implemented in this pass.</b> The folder structure below is
 * complete and matches the roadmap exactly; see {@code CONTINUATION.md} at the repo
 * root for the recommended build order. Each sub-package's {@code package-info.java}
 * lists the specific classes the roadmap calls for in that layer.
 *
 * <ul>
 *   <li>{@code domain} — Notification, DeliveryPolicy, RetryPolicy.</li>
 *   <li>{@code application} — DispatchNotificationUseCase — @Async @TransactionalEventListener handlers subscribed to ComplaintStatusChangedEvent, TaskSlaWarningEvent, AppointmentReminderEvent, AuthAuditEvent (password reset), etc.</li>
 *   <li>{@code infrastructure} — EmailAdapter (SMTP via spring-boot-starter-mail, already declared), SmsAdapter (provider REST client) — both behind a small NotificationChannelAdapter interface.</li>
 *   <li>{@code presentation} — Admin delivery-report endpoints: GET /api/notifications/delivery-failures.</li>
 * </ul>
 */
package kz.shymkent.smartcity.notification;
