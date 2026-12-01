package kz.shymkent.smartcity.opendata.infrastructure;

import kz.shymkent.smartcity.opendata.domain.Dataset;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DatasetRepository extends JpaRepository<Dataset, UUID> {
    List<Dataset> findAllByOrderByTitleAsc();
    Optional<Dataset> findBySlug(String slug);
}
