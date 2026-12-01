package kz.shymkent.smartcity.fleet.presentation;

import jakarta.validation.Valid;
import kz.shymkent.smartcity.fleet.application.GetFleetSnapshotUseCase;
import kz.shymkent.smartcity.fleet.application.RecordVehiclePositionUseCase;
import kz.shymkent.smartcity.fleet.application.VehicleSnapshot;
import kz.shymkent.smartcity.fleet.application.DeviceCredentialService;
import kz.shymkent.smartcity.fleet.infrastructure.VehicleRepository;
import kz.shymkent.smartcity.fleet.infrastructure.VehiclePositionRepository;
import kz.shymkent.smartcity.shared.security.DepartmentAccessPolicy;
import kz.shymkent.smartcity.shared.geo.GeoPoints;
import java.util.Map;
import kz.shymkent.smartcity.fleet.presentation.dto.RecordPositionRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/** Mini-project #8 (GPS Fleet Monitoring). Internal operational tooling -- staff-only,
 *  unlike the public, aggregated fleet numbers on the Open Data portal (mini-project #9). */
@RestController
@RequestMapping("/api/fleet")
public class FleetController {

    private final GetFleetSnapshotUseCase getFleetSnapshotUseCase;
    private final RecordVehiclePositionUseCase recordVehiclePositionUseCase;
    private final DeviceCredentialService credentials;
    private final VehicleRepository vehiclesRepository;
    private final VehiclePositionRepository positionsRepository;
    private final DepartmentAccessPolicy access;

    public FleetController(GetFleetSnapshotUseCase getFleetSnapshotUseCase, RecordVehiclePositionUseCase recordVehiclePositionUseCase,
                           DeviceCredentialService credentials, VehicleRepository vehiclesRepository,
                           VehiclePositionRepository positionsRepository, DepartmentAccessPolicy access) {
        this.getFleetSnapshotUseCase = getFleetSnapshotUseCase;
        this.recordVehiclePositionUseCase = recordVehiclePositionUseCase;
        this.credentials=credentials; this.vehiclesRepository=vehiclesRepository;
        this.positionsRepository=positionsRepository;this.access=access;
    }

    @GetMapping("/vehicles")
    @PreAuthorize("hasAnyRole('DEPARTMENT_STAFF','DEPARTMENT_HEAD','CITY_EXECUTIVE','SYSTEM_ADMINISTRATOR')")
    public List<VehicleSnapshot> vehicles() {
        var principal = kz.shymkent.smartcity.shared.security.CurrentUser.require();
        var all = getFleetSnapshotUseCase.all();
        if (principal.getRole() == kz.shymkent.smartcity.shared.security.Role.CITY_EXECUTIVE ||
                principal.getRole() == kz.shymkent.smartcity.shared.security.Role.SYSTEM_ADMINISTRATOR) return all;
        return all.stream().filter(v -> v.departmentId().equals(principal.getDepartmentId())).toList();
    }

    @PostMapping("/vehicles/{id}/positions")
    @PreAuthorize("permitAll()")
    public ResponseEntity<Void> recordPosition(@PathVariable UUID id,
            @RequestHeader(value="X-Device-Token", required=false) String token,
            @Valid @RequestBody RecordPositionRequest request) {
        credentials.authorize(id,token);
        recordVehiclePositionUseCase.record(id, request.latitude(), request.longitude(), request.speedKmh(), request.headingDegrees());
        return ResponseEntity.status(201).build();
    }

    @PostMapping("/vehicles/{id}/device-token")
    @PreAuthorize("hasRole('SYSTEM_ADMINISTRATOR')")
    public Map<String,String> provisionDevice(@PathVariable UUID id) {
        return Map.of("token", credentials.provision(id));
    }

    @GetMapping("/vehicles/{id}/history")
    @PreAuthorize("hasAnyRole('DEPARTMENT_STAFF','DEPARTMENT_HEAD','CITY_EXECUTIVE','SYSTEM_ADMINISTRATOR')")
    public List<Map<String,Object>> history(@PathVariable UUID id) {
        var vehicle = vehiclesRepository.findById(id).orElseThrow(() ->
                new kz.shymkent.smartcity.shared.exception.ResourceNotFoundException("Vehicle not found."));
        access.requireDepartment(vehicle.getDepartmentId());
        return positionsRepository.findTop50ByVehicleIdOrderByRecordedAtDesc(id).stream().map(p -> {
            Map<String,Object> item = new java.util.LinkedHashMap<>();
            item.put("latitude", GeoPoints.latitudeOf(p.getPosition()));
            item.put("longitude", GeoPoints.longitudeOf(p.getPosition()));
            item.put("recordedAt", p.getRecordedAt());
            item.put("speedKmh", p.getSpeedKmh());
            return item;
        }).toList();
    }
}
