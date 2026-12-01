package kz.shymkent.smartcity.opendata.application;

import kz.shymkent.smartcity.opendata.domain.Dataset;

import java.util.UUID;

public record DatasetSummary(UUID id, String slug, String title, String description, String category,
                              String updateFrequency) {
    public static DatasetSummary from(Dataset d) {
        return new DatasetSummary(d.getId(), d.getSlug(), d.getTitle(), d.getDescription(), d.getCategory(), d.getUpdateFrequency());
    }
}
