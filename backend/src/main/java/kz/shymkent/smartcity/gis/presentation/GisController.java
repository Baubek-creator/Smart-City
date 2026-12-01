package kz.shymkent.smartcity.gis.presentation;

import kz.shymkent.smartcity.gis.application.GetPublicMapDataUseCase;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.access.prepost.PreAuthorize;

import java.util.Map;
import java.util.UUID;

/** Mini-project #5. Public by design -- the roadmap's own security note in
 *  {@code SecurityConfig} anticipated exactly this endpoint ("GET /api/gis/map/public").
 *  Layer upload/versioning/rollback (GIS Analyst tooling) is still "Not started" -- see
 *  CONTINUATION.md; this pass covers the read/display side the other 9 mini-projects
 *  actually need. */
@RestController
@RequestMapping("/api/gis")
public class GisController {

    private final GetPublicMapDataUseCase getPublicMapDataUseCase;

    public GisController(GetPublicMapDataUseCase getPublicMapDataUseCase) {
        this.getPublicMapDataUseCase = getPublicMapDataUseCase;
    }

    @GetMapping("/map/internal")
    @PreAuthorize("hasAnyRole('DEPARTMENT_STAFF','DEPARTMENT_HEAD','CITY_EXECUTIVE','SYSTEM_ADMINISTRATOR')")
    public Map<String,Object> internal(@RequestParam(required=false) String status,
            @RequestParam(required=false) UUID categoryId,@RequestParam(required=false) UUID districtId, @RequestParam(required=false) java.util.List<Double> bounds) {
        if (bounds != null && (bounds.size() != 4 || bounds.stream().anyMatch(v -> v == null || !Double.isFinite(v))
                || bounds.get(0) > bounds.get(2) || bounds.get(1) > bounds.get(3))) {
            throw new kz.shymkent.smartcity.shared.exception.ValidationException("Invalid map bounds.");
        }
        return getPublicMapDataUseCase.getStaffMapData(status, categoryId, districtId, bounds);
    }

    @GetMapping("/map")
    @PreAuthorize("permitAll()")
    public Map<String, Object> map(@RequestParam(required = false) String status,
                                    @RequestParam(required = false) UUID categoryId,
                                    @RequestParam(required = false) UUID districtId) {
        return getPublicMapDataUseCase.getMapData(status, categoryId, districtId);
    }
}
