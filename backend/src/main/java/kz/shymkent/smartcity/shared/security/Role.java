package kz.shymkent.smartcity.shared.security;

/**
 * The full role set from the SRS RBAC matrix. Kept as a single shared enum (rather than
 * scattering role strings across modules) so every {@code @PreAuthorize} expression in
 * the codebase refers to the same constant set.
 */
public enum Role {
    CITIZEN,
    DEPARTMENT_STAFF,
    DEPARTMENT_HEAD,
    CITY_EXECUTIVE,
    SYSTEM_ADMINISTRATOR,
    GIS_ANALYST,
    KNOWLEDGE_CURATOR;

    /** Roles for which MFA enrollment is mandatory at login (BR-AUTH-01). */
    public boolean isStaffRole() {
        return this != CITIZEN;
    }
}
