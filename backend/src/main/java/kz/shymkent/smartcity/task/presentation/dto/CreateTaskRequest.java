package kz.shymkent.smartcity.task.presentation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record CreateTaskRequest(@NotBlank @jakarta.validation.constraints.Size(max = 200) String title, @jakarta.validation.constraints.Size(max = 5000) String description, @NotNull UUID departmentId) {
}
