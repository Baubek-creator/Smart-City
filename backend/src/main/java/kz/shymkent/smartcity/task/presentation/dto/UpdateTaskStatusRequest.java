package kz.shymkent.smartcity.task.presentation.dto;

import jakarta.validation.constraints.NotNull;
import kz.shymkent.smartcity.task.domain.TaskStatus;

public record UpdateTaskStatusRequest(@NotNull TaskStatus status, @jakarta.validation.constraints.Size(max = 2000) String reason) {
}
