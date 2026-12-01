package kz.almaty.smartcity.user.infrastructure;

import kz.almaty.smartcity.user.domain.StaffProfile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface StaffProfileRepository extends JpaRepository<StaffProfile, UUID> {
    List<StaffProfile> findByDepartmentId(UUID departmentId);
}
