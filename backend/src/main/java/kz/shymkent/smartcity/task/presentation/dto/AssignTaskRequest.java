package kz.shymkent.smartcity.task.presentation.dto;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record AssignTaskRequest(@NotNull UUID assigneeId) {
}
