package kz.shymkent.smartcity.shared.exception;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Consistent, localized, non-technical error payload returned for every failed
 * request (QR-ERR-01). {@code fieldErrors} is populated only for validation failures.
 */
public record ApiError(
        String errorCode,
        String message,
        Instant timestamp,
        String path,
        List<FieldError> fieldErrors
) {
    public record FieldError(String field, String message) {}

    public static ApiError of(String errorCode, String message, String path) {
        return new ApiError(errorCode, message, Instant.now(), path, List.of());
    }

    public static ApiError validation(String message, String path, Map<String, String> errors) {
        List<FieldError> fieldErrors = errors.entrySet().stream()
                .map(e -> new FieldError(e.getKey(), e.getValue()))
                .toList();
        return new ApiError("VALIDATION_ERROR", message, Instant.now(), path, fieldErrors);
    }
}
