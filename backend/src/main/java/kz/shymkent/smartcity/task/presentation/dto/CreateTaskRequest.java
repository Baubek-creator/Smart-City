package kz.shymkent.smartcity.task.presentation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record CreateTaskRequest(@NotBlank String title, String description, @NotNull UUID departmentId) {
}
