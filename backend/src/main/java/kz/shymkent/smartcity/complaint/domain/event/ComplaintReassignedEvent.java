package kz.shymkent.smartcity.complaint.domain.event;

import java.util.UUID;

public record ComplaintReassignedEvent(UUID complaintId, UUID departmentId, UUID changedBy) {
}
