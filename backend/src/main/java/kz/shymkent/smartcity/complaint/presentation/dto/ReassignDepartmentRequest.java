package kz.shymkent.smartcity.complaint.presentation.dto;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record ReassignDepartmentRequest(@NotNull UUID departmentId, @jakarta.validation.constraints.Size(max = 2000) String note) {
}
