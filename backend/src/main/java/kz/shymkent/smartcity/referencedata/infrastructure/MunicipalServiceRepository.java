package kz.shymkent.smartcity.referencedata.infrastructure;

import kz.shymkent.smartcity.referencedata.domain.MunicipalService;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface MunicipalServiceRepository extends JpaRepository<MunicipalService, UUID> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select s from MunicipalService s where s.id = :id")
    java.util.Optional<MunicipalService> lockById(@org.springframework.data.repository.query.Param("id") UUID id);

    List<MunicipalService> findByArchivedFalseOrderByNameAsc();
}
