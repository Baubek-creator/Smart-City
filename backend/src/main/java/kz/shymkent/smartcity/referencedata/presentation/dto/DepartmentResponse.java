package kz.shymkent.smartcity.referencedata.presentation.dto;

import kz.shymkent.smartcity.referencedata.domain.Department;

import java.util.UUID;

public record DepartmentResponse(UUID id, String code, String name, String description) {
    public static DepartmentResponse from(Department d) {
        return new DepartmentResponse(d.getId(), d.getCode(), d.getName(), d.getDescription());
    }
}
