package kz.shymkent.smartcity.referencedata.presentation;

import org.springframework.security.access.prepost.PreAuthorize;

import kz.shymkent.smartcity.referencedata.infrastructure.CategoryRepository;
import kz.shymkent.smartcity.referencedata.infrastructure.DepartmentRepository;
import kz.shymkent.smartcity.referencedata.infrastructure.DistrictRepository;
import kz.shymkent.smartcity.referencedata.infrastructure.MunicipalServiceRepository;
import kz.shymkent.smartcity.referencedata.presentation.dto.CategoryResponse;
import kz.shymkent.smartcity.referencedata.presentation.dto.DepartmentResponse;
import kz.shymkent.smartcity.referencedata.presentation.dto.DistrictResponse;
import kz.shymkent.smartcity.referencedata.presentation.dto.ServiceResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Phase 5 (Reference Data), deliberately scoped down to read-only lookups for this pass:
 * every other module (complaint submission form, GIS filters, Open Data catalog) needs
 * departments/categories/districts to populate dropdowns and labels. Full admin CRUD
 * (create/archive a category, manage SLA policies) is still "Not started" -- see
 * CONTINUATION.md. Public/permitAll: this data has no sensitivity and the complaint
 * submission form must work for anonymous citizens too.
 */
@RestController
@RequestMapping("/api/reference-data")
public class ReferenceDataController {

    private final DepartmentRepository departmentRepository;
    private final CategoryRepository categoryRepository;
    private final DistrictRepository districtRepository;
    private final MunicipalServiceRepository serviceRepository;

    public ReferenceDataController(DepartmentRepository departmentRepository, CategoryRepository categoryRepository,
                                    DistrictRepository districtRepository, MunicipalServiceRepository serviceRepository) {
        this.departmentRepository = departmentRepository;
        this.categoryRepository = categoryRepository;
        this.districtRepository = districtRepository;
        this.serviceRepository = serviceRepository;
    }

    @GetMapping("/departments")
    @PreAuthorize("permitAll()")
    public List<DepartmentResponse> departments() {
        return departmentRepository.findByArchivedFalseOrderByNameAsc().stream().map(DepartmentResponse::from).toList();
    }

    @GetMapping("/categories")
    @PreAuthorize("permitAll()")
    public List<CategoryResponse> categories() {
        return categoryRepository.findByArchivedFalseOrderByCodeAsc().stream().map(CategoryResponse::from).toList();
    }

    @GetMapping("/districts")
    @PreAuthorize("permitAll()")
    public List<DistrictResponse> districts() {
        return districtRepository.findAllByOrderByNameAsc().stream().map(DistrictResponse::from).toList();
    }

    @GetMapping("/services")
    @PreAuthorize("permitAll()")
    public List<ServiceResponse> services() {
        return serviceRepository.findByArchivedFalseOrderByNameAsc().stream().map(ServiceResponse::from).toList();
    }
}
