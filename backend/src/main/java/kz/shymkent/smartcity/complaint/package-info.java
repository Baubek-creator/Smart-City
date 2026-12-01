/**
 * Phase 6 — Complaint Management.
 *
 * <p>The core citizen-to-government workflow: submit, route, assign, resolve, rate. Still the largest module by business-rule density (BR-CMP-*).
 *
 * <p><b>Status: not yet implemented in this pass.</b> The folder structure below is
 * complete and matches the roadmap exactly; see {@code CONTINUATION.md} at the repo
 * root for the recommended build order. Each sub-package's {@code package-info.java}
 * lists the specific classes the roadmap calls for in that layer.
 *
 * <ul>
 *   <li>{@code domain} — Complaint (aggregate root), ComplaintStatus (state machine, no skipped transitions), DuplicateDetectionPolicy.</li>
 *   <li>{@code application} — CreateComplaintUseCase (validate -> duplicate-check -> persist -> publish ComplaintCreatedEvent AFTER_COMMIT), AssignComplaintUseCase, UpdateStatusUseCase, RateComplaintUseCase.</li>
 *   <li>{@code infrastructure} — ComplaintRepository (JPA), event publication wiring, SLA-breach @Scheduled scanner.</li>
 *   <li>{@code presentation} — ComplaintController: POST /api/complaints, GET /api/complaints/{referenceNumber} (anonymous), GET/PATCH /api/complaints, POST /api/complaints/{id}/rating.</li>
 * </ul>
 */
package kz.shymkent.smartcity.complaint;
