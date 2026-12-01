package kz.shymkent.smartcity.referencedata.infrastructure;

import kz.shymkent.smartcity.referencedata.domain.District;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DistrictRepository extends JpaRepository<District, UUID> {
    List<District> findAllByOrderByNameAsc();
    Optional<District> findByCode(String code);
}
