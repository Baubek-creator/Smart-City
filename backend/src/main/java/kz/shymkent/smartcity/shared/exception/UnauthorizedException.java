package kz.shymkent.smartcity.shared.exception;

import org.springframework.http.HttpStatus;

/**
 * Generic "invalid credentials" failure. Message is intentionally non-specific
 * (never reveals whether the email or the password was wrong) per BR-AUTH security
 * guidance.
 */
public class UnauthorizedException extends ApplicationException {
    public UnauthorizedException(String message) {
        super("UNAUTHORIZED", message, HttpStatus.UNAUTHORIZED);
    }
}
