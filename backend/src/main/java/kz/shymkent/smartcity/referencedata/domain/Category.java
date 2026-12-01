package kz.shymkent.smartcity.referencedata.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.UUID;

/** Maps to {@code org.categories}. {@code defaultDepartmentId} is a plain UUID, not a
 *  JPA relation -- Department lives in the same module here, but complaint/gis/ai read
 *  this table too, and every module in this codebase references another module's rows
 *  by id, never by cross-schema JPA association (see ADR on module boundaries). */
@Entity
@Table(name = "categories", schema = "org")
public class Category {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true)
    private String code;

    @Column(name = "default_department_id")
    private UUID defaultDepartmentId;

    @Column(name = "requires_geolocation", nullable = false)
    private boolean requiresGeolocation = true;

    @Column(nullable = false)
    private boolean archived = false;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Category() {
    }

    public UUID getId() { return id; }
    public String getCode() { return code; }
    public UUID getDefaultDepartmentId() { return defaultDepartmentId; }
    public boolean isRequiresGeolocation() { return requiresGeolocation; }
    public boolean isArchived() { return archived; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
