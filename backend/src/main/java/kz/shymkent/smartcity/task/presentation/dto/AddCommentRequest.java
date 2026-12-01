package kz.shymkent.smartcity.task.presentation.dto;

import jakarta.validation.constraints.NotBlank;

public record AddCommentRequest(@NotBlank @jakarta.validation.constraints.Size(max = 4000) String body, boolean internal) {
}
