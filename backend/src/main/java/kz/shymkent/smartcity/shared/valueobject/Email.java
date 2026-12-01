package kz.shymkent.smartcity.shared.valueobject;

import kz.shymkent.smartcity.shared.exception.ValidationException;

import java.util.regex.Pattern;

public record Email(String value) {

    private static final Pattern PATTERN =
            Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    public Email {
        if (value == null || !PATTERN.matcher(value).matches()) {
            throw new ValidationException("Invalid email address.");
        }
        value = value.trim().toLowerCase();
    }
}
