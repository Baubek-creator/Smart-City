package kz.shymkent.smartcity.fleet.infrastructure;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;
public interface VehicleCredentialRepository extends JpaRepository<VehicleCredential,UUID> {}
