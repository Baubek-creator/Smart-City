package kz.shymkent.smartcity.task.presentation.dto;

import jakarta.validation.constraints.NotBlank;

public record AddCommentRequest(@NotBlank String body, boolean internal) {
}
