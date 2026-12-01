package kz.almaty.smartcity.task.presentation.dto;

import jakarta.validation.constraints.NotNull;
import kz.almaty.smartcity.task.domain.TaskStatus;

public record UpdateTaskStatusRequest(@NotNull TaskStatus status, @jakarta.validation.constraints.Size(max = 2000) String reason) {
}
