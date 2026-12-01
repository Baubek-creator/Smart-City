package kz.shymkent.smartcity.referencedata.presentation.dto;

import kz.shymkent.smartcity.referencedata.domain.MunicipalService;

import java.util.UUID;

public record ServiceResponse(UUID id, UUID departmentId, String code, String name, int durationMinutes) {
    public static ServiceResponse from(MunicipalService s) {
        return new ServiceResponse(s.getId(), s.getDepartmentId(), s.getCode(), s.getName(), s.getDurationMinutes());
    }
}
