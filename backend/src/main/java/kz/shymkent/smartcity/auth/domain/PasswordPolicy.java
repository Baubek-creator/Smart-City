package kz.shymkent.smartcity.auth.domain;

import kz.shymkent.smartcity.shared.exception.ValidationException;

import java.util.regex.Pattern;

/**
 * BR-AUTH-04: minimum 10 characters, at least one upper, one lower, one digit, one
 * special character. Centralized here so registration, password-reset-confirm, and any
 * future "change password" use case all enforce exactly the same rule.
 */
public final class PasswordPolicy {

    private static final int MIN_LENGTH = 10;
    private static final Pattern UPPER = Pattern.compile("[A-Z]");
    private static final Pattern LOWER = Pattern.compile("[a-z]");
    private static final Pattern DIGIT = Pattern.compile("\\d");
    private static final Pattern SPECIAL = Pattern.compile("[^A-Za-z0-9]");

    private PasswordPolicy() {
    }

    public static void validate(String rawPassword) {
        if (rawPassword == null || rawPassword.length() < MIN_LENGTH
                || !UPPER.matcher(rawPassword).find()
                || !LOWER.matcher(rawPassword).find()
                || !DIGIT.matcher(rawPassword).find()
                || !SPECIAL.matcher(rawPassword).find()) {
            throw new ValidationException(
                    "Password must be at least " + MIN_LENGTH +
                    " characters and include upper case, lower case, a digit, and a special character.");
        }
    }
}
