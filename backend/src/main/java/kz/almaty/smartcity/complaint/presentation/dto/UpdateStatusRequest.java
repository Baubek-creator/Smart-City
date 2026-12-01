package kz.almaty.smartcity.complaint.presentation.dto;

import jakarta.validation.constraints.NotNull;
import kz.almaty.smartcity.complaint.domain.ComplaintStatus;

public record UpdateStatusRequest(@NotNull ComplaintStatus status, @jakarta.validation.constraints.Size(max = 2000) String note) {
}
