package kz.almaty.smartcity.user.infrastructure;

import kz.almaty.smartcity.user.domain.Citizen;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface CitizenRepository extends JpaRepository<Citizen, UUID> {
}
