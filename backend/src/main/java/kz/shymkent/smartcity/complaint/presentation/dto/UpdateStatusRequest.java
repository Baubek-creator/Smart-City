package kz.shymkent.smartcity.complaint.presentation.dto;

import jakarta.validation.constraints.NotNull;
import kz.shymkent.smartcity.complaint.domain.ComplaintStatus;

public record UpdateStatusRequest(@NotNull ComplaintStatus status, String note) {
}
