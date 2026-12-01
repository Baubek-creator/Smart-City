package kz.shymkent.smartcity.referencedata.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.locationtech.jts.geom.MultiPolygon;

import java.time.Instant;
import java.util.UUID;

/** Maps to {@code org.districts}, including its PostGIS boundary polygon (mini-project
 *  #5, GIS map). {@code boundary} needs {@code hibernate-spatial} on the classpath (added
 *  to {@code build.gradle.kts} alongside this pass) to map cleanly to a JTS
 *  {@link MultiPolygon} under Hibernate's strict {@code ddl-auto=validate}. */
@Entity
@Table(name = "districts", schema = "org")
public class District {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true)
    private String code;

    @Column(nullable = false)
    private String name;

    @Column(columnDefinition = "geometry(MultiPolygon,4326)")
    private MultiPolygon boundary;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected District() {
    }

    public UUID getId() { return id; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public MultiPolygon getBoundary() { return boundary; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
