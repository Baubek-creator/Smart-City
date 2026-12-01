/**
 * Phase 13 — Audit Module.
 *
 * <p>Immutable, cross-cutting audit log. Subscribes generically to shared.event.DomainAuditableEvent so every module gets audit coverage automatically.
 *
 * <p><b>Status: not yet implemented in this pass.</b> The folder structure below is
 * complete and matches the roadmap exactly; see {@code CONTINUATION.md} at the repo
 * root for the recommended build order. Each sub-package's {@code package-info.java}
 * lists the specific classes the roadmap calls for in that layer.
 *
 * <ul>
 *   <li>{@code domain} — AuditEntry (write-once read model over audit.audit_log).</li>
 *   <li>{@code application} — RecordAuditEntryUseCase (@EventListener(DomainAuditableEvent.class) — one listener, every module's events), QueryAuditLogUseCase.</li>
 *   <li>{@code infrastructure} — AuditRepository — append-only; DB triggers (Phase 2 migrations) additionally enforce immutability at the database level, not just in application code.</li>
 *   <li>{@code presentation} — AuditLogController — read-only, System-Administrator-only, and itself access-logged (the recursive requirement from SR-AUD-04).</li>
 * </ul>
 */
package kz.shymkent.smartcity.audit;
