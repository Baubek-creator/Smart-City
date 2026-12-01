/**
 * Phase 11 — Report Module.
 *
 * <p>PDF/Excel export, split out as its own module per the roadmap's explicit critique-driven recommendation.
 *
 * <p><b>Status: not yet implemented in this pass.</b> The folder structure below is
 * complete and matches the roadmap exactly; see {@code CONTINUATION.md} at the repo
 * root for the recommended build order. Each sub-package's {@code package-info.java}
 * lists the specific classes the roadmap calls for in that layer.
 *
 * <ul>
 *   <li>{@code domain} — Report specification value objects (filters, requested format).</li>
 *   <li>{@code application} — ExportPdfReportUseCase, ExportExcelReportUseCase — both embed requester identity + generation timestamp (BR-DSH-03).</li>
 *   <li>{@code infrastructure} — PDF generation (itext7 / OpenPDF), Excel generation (Apache POI) — both already declared in build.gradle.kts.</li>
 *   <li>{@code presentation} — ReportController: POST /api/reports/export?format=pdf|excel.</li>
 * </ul>
 */
package kz.shymkent.smartcity.report;
