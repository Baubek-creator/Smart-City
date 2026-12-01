package kz.shymkent.smartcity.opendata.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.UUID;

/** Maps to {@code opendata.datasets} -- a catalog entry describing a published dataset
 *  (mini-project #9). Only metadata lives here; the actual values are always computed
 *  live by {@code GetDatasetContentUseCase}, never snapshotted into this table. */
@Entity
@Table(name = "datasets", schema = "opendata")
public class Dataset {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true)
    private String slug;

    @Column(nullable = false)
    private String title;

    private String description;

    private String category;

    @Column(name = "update_frequency", nullable = false)
    private String updateFrequency;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Dataset() {
    }

    public UUID getId() { return id; }
    public String getSlug() { return slug; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public String getCategory() { return category; }
    public String getUpdateFrequency() { return updateFrequency; }
    public Instant getCreatedAt() { return createdAt; }
}
