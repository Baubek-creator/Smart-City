/**
 * Phase 13 — Administration Panel.
 *
 * <p>Role/permission management, security policy configuration, active-session administration, system parameters.
 *
 * <p><b>Status: not yet implemented in this pass.</b> The folder structure below is
 * complete and matches the roadmap exactly; see {@code CONTINUATION.md} at the repo
 * root for the recommended build order. Each sub-package's {@code package-info.java}
 * lists the specific classes the roadmap calls for in that layer.
 *
 * <ul>
 *   <li>{@code domain} — Security policy value objects (password rules, session timeouts, MFA toggles).</li>
 *   <li>{@code application} — ManageRolesUseCase, ConfigureSecurityPolicyUseCase, ForceTerminateSessionUseCase.</li>
 *   <li>{@code infrastructure} — Repositories over identity.roles / identity.permissions / config.system_settings.</li>
 *   <li>{@code presentation} — AdminController: /api/roles, /api/config/security-policy, /api/config/system-parameters.</li>
 * </ul>
 */
package kz.shymkent.smartcity.admin;
