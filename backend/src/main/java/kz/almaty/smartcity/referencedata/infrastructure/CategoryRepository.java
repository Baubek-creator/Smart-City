package kz.almaty.smartcity.referencedata.infrastructure;

import kz.almaty.smartcity.referencedata.domain.Category;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CategoryRepository extends JpaRepository<Category, UUID> {
    List<Category> findByArchivedFalseOrderByCodeAsc();
    Optional<Category> findByCode(String code);
}
