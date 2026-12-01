package kz.shymkent.smartcity.shared.valueobject;

import kz.shymkent.smartcity.shared.exception.ValidationException;

import java.util.regex.Pattern;

/** Kazakhstan-format phone number, e.g. +7 701 234 5678. */
public record PhoneNumber(String value) {

    private static final Pattern PATTERN = Pattern.compile("^\\+7\\d{10}$");

    public PhoneNumber {
        if (value == null) {
            throw new ValidationException("Phone number is required.");
        }
        String normalized = value.replaceAll("[\\s()-]", "");
        if (!PATTERN.matcher(normalized).matches()) {
            throw new ValidationException("Invalid phone number. Expected format: +7XXXXXXXXXX");
        }
        value = normalized;
    }
}
