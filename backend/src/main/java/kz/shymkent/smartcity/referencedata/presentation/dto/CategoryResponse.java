package kz.shymkent.smartcity.referencedata.presentation.dto;

import kz.shymkent.smartcity.referencedata.domain.Category;

import java.util.UUID;

public record CategoryResponse(UUID id, String code, UUID defaultDepartmentId, boolean requiresGeolocation) {
    public static CategoryResponse from(Category c) {
        return new CategoryResponse(c.getId(), c.getCode(), c.getDefaultDepartmentId(), c.isRequiresGeolocation());
    }
}
