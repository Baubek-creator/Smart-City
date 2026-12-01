/**
 * Phase 7 — GIS Map.
 *
 * <p>Layered, role-scoped interactive map (Leaflet + OSM on the frontend, PostGIS queries here) — in-process module, not a separate service.
 *
 * <p><b>Status: not yet implemented in this pass.</b> The folder structure below is
 * complete and matches the roadmap exactly; see {@code CONTINUATION.md} at the repo
 * root for the recommended build order. Each sub-package's {@code package-info.java}
 * lists the specific classes the roadmap calls for in that layer.
 *
 * <ul>
 *   <li>{@code domain} — GISLayer, LayerVersion, LayerPermission.</li>
 *   <li>{@code application} — UploadLayerUseCase, RollbackLayerUseCase, GetPublicMapDataUseCase, GetHeatmapUseCase.</li>
 *   <li>{@code infrastructure} — PostGIS query adapters; read-only @EventListener projection off ComplaintCreatedEvent/ComplaintStatusChangedEvent (never writes back to complaint).</li>
 *   <li>{@code presentation} — GisController: GET /api/gis/map/public, GET /api/gis/map/internal, GET /api/gis/map/heatmap, layer CRUD.</li>
 * </ul>
 */
package kz.shymkent.smartcity.gis;
