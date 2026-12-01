/**
 * Phase 6 — File Storage Module.
 *
 * <p>Attachment upload/serving for complaints, split out as its own module (not folded into complaint) per the roadmap's explicit critique-driven recommendation.
 *
 * <p><b>Status: not yet implemented in this pass.</b> The folder structure below is
 * complete and matches the roadmap exactly; see {@code CONTINUATION.md} at the repo
 * root for the recommended build order. Each sub-package's {@code package-info.java}
 * lists the specific classes the roadmap calls for in that layer.
 *
 * <ul>
 *   <li>{@code domain} — AttachmentPolicy (5-file cap, size/type limits, BR-CMP-07).</li>
 *   <li>{@code application} — UploadAttachmentUseCase, GenerateSignedUrlUseCase.</li>
 *   <li>{@code infrastructure} — LocalDiskAdapter (dev) / S3-compatible adapter (prod, MinIO), MalwareScanAdapter (stub-or-ClamAV).</li>
 *   <li>{@code presentation} — AttachmentController: POST /api/complaints/{id}/attachments, GET /api/attachments/{id}/signed-url.</li>
 * </ul>
 */
package kz.shymkent.smartcity.filestorage;
