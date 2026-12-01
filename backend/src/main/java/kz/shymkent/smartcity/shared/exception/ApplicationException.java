package kz.shymkent.smartcity.shared.exception;

import org.springframework.http.HttpStatus;

/**
 * Base type for all business/application-level exceptions across every module.
 * Carries a stable, non-technical, localizable error code (never a raw stack trace or
 * SQL message) so {@link GlobalExceptionHandler} can turn it into a consistent,
 * localized {@link ApiError} response (QR-ERR-01).
 */
public class ApplicationException extends RuntimeException {

    private final String errorCode;
    private final HttpStatus status;

    public ApplicationException(String errorCode, String message, HttpStatus status) {
        super(message);
        this.errorCode = errorCode;
        this.status = status;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
