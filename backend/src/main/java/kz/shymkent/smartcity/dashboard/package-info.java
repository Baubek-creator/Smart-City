/**
 * Phase 11 — Dashboard (Analytics).
 *
 * <p>Role-scoped analytics, reading directly from operational tables via indexed queries/materialized views — no separate OLAP warehouse at this scale.
 *
 * <p><b>Status: not yet implemented in this pass.</b> The folder structure below is
 * complete and matches the roadmap exactly; see {@code CONTINUATION.md} at the repo
 * root for the recommended build order. Each sub-package's {@code package-info.java}
 * lists the specific classes the roadmap calls for in that layer.
 *
 * <ul>
 *   <li>{@code domain} — DashboardScope resolution rules (BR-DSH-01: Department Staff/Head/City Executive see different slices).</li>
 *   <li>{@code application} — GetScopedDashboardUseCase, GetHeatmapUseCase.</li>
 *   <li>{@code infrastructure} — Direct query adapters against complaint/task/appt tables using the composite indexes from the Phase 2 schema; optional materialized views refreshed on a schedule.</li>
 *   <li>{@code presentation} — DashboardController: GET /api/dashboard, GET /api/dashboard/drill-down, GET /api/dashboard/compare.</li>
 * </ul>
 */
package kz.shymkent.smartcity.dashboard;
