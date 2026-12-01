package kz.shymkent.smartcity.complaint.presentation.dto;

import jakarta.validation.constraints.NotNull;
import kz.shymkent.smartcity.complaint.domain.ComplaintStatus;

public record UpdateStatusRequest(@NotNull ComplaintStatus status, @jakarta.validation.constraints.Size(max = 2000) String note) {
}
