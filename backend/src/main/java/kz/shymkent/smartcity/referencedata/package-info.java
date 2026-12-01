/**
 * Phase 5 — Reference Data Module.
 *
 * <p>Departments, districts, categories (+ translations), SLA policies, and services — the configuration backbone every other module routes and reports against.
 *
 * <p><b>Status: not yet implemented in this pass.</b> The folder structure below is
 * complete and matches the roadmap exactly; see {@code CONTINUATION.md} at the repo
 * root for the recommended build order. Each sub-package's {@code package-info.java}
 * lists the specific classes the roadmap calls for in that layer.
 *
 * <ul>
 *   <li>{@code domain} — Department, District, Category, SLAPolicy, Service, RoutingPolicy (a genuinely swappable domain service: category -> default department).</li>
 *   <li>{@code application} — CRUD use cases for departments/districts/categories/SLA policies/services; archive-not-delete workflow; delegated bounded SLA adjustment.</li>
 *   <li>{@code infrastructure} — JPA repositories for org.departments / org.districts / org.categories / org.sla_policies / org.services.</li>
 *   <li>{@code presentation} — REST controllers: /api/departments, /api/districts, /api/categories (+/translations), /api/sla-policies, /api/services.</li>
 * </ul>
 */
package kz.shymkent.smartcity.referencedata;
