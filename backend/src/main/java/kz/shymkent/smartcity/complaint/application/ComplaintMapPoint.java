package kz.shymkent.smartcity.complaint.application;

import kz.shymkent.smartcity.complaint.domain.ComplaintStatus;

import java.time.Instant;
import java.util.UUID;

/** One pin for the GIS map (mini-project #5), produced by
 *  {@link GetComplaintsForMapUseCase} and consumed by {@code gis.application.GetPublicMapDataUseCase} --
 *  this is the one, narrow, read-only surface {@code gis} is allowed to depend on instead
 *  of {@code complaint.infrastructure} directly. */
public record ComplaintMapPoint(
        UUID id,
        String referenceNumber,
        String title,
        ComplaintStatus status,
        UUID categoryId,
        UUID departmentId,
        UUID districtId,
        double latitude,
        double longitude,
        Instant createdAt
) {
}
