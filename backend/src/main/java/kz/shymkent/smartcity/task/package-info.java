/**
 * Phase 9 — Internal Task Management.
 *
 * <p>Converts complaints (and manual work items) into assignable, SLA-tracked tasks with escalation and audit trail.
 *
 * <p><b>Status: not yet implemented in this pass.</b> The folder structure below is
 * complete and matches the roadmap exactly; see {@code CONTINUATION.md} at the repo
 * root for the recommended build order. Each sub-package's {@code package-info.java}
 * lists the specific classes the roadmap calls for in that layer.
 *
 * <ul>
 *   <li>{@code domain} — Task aggregate, TaskStatus state machine.</li>
 *   <li>{@code application} — CreateTaskFromComplaintUseCase (@TransactionalEventListener on ComplaintCreatedEvent, AFTER_COMMIT), AssignTaskUseCase, ResolveTaskUseCase.</li>
 *   <li>{@code infrastructure} — TaskRepository (JPA), SLA warning/breach @Scheduled jobs.</li>
 *   <li>{@code presentation} — TaskController: GET /api/tasks, PATCH /api/tasks/{id}/status, POST /api/tasks/{id}/reassign, POST /api/tasks/{id}/comments.</li>
 * </ul>
 */
package kz.shymkent.smartcity.task;
