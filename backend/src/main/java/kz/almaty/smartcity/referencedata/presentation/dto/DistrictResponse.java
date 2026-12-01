package kz.almaty.smartcity.referencedata.presentation.dto;

import kz.almaty.smartcity.referencedata.domain.District;

import java.util.UUID;

public record DistrictResponse(UUID id, String code, String name) {
    public static DistrictResponse from(District d) {
        return new DistrictResponse(d.getId(), d.getCode(), d.getName());
    }
}
