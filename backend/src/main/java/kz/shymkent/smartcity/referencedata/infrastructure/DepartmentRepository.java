package kz.shymkent.smartcity.referencedata.infrastructure;

import kz.shymkent.smartcity.referencedata.domain.Department;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DepartmentRepository extends JpaRepository<Department, UUID> {
    List<Department> findByArchivedFalseOrderByNameAsc();
    Optional<Department> findByCode(String code);
}
