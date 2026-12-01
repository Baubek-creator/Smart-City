package kz.shymkent.smartcity.auth.domain;

import kz.shymkent.smartcity.shared.exception.ValidationException;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/** Length instead of composition rules, plus lists of common and context-specific passwords (ASVS 6.2). */
public final class PasswordPolicy {

    public static final int MIN_LENGTH = 12;
    public static final int MAX_LENGTH = 128;
    /** Documented in docs/security.md. A password may contain such a word but must not consist mostly of it. */
    private static final List<String> CONTEXT = List.of("smartshymkent", "smart shymkent", "shymkent", "chimkent", "smartcity",
            "шымкент", "чимкент", "akimat", "акимат", "qazaqstan", "kazakhstan", "казахстан", "password", "пароль", "qwerty");
    private static final Set<String> COMMON = load();

    private PasswordPolicy() {
    }

    public static void validate(String password, String... personal) {
        if (password == null || password.codePointCount(0, password.length()) < MIN_LENGTH || password.length() > MAX_LENGTH) {
            throw new ValidationException("Password must have " + MIN_LENGTH + " to " + MAX_LENGTH + " characters.");
        }
        String lower = password.toLowerCase(Locale.ROOT);
        String plain = lower.replace('0', 'o').replace('1', 'i').replace('3', 'e').replace('4', 'a').replace('5', 's').replace('@', 'a').replace('$', 's');
        if (COMMON.contains(lower) || COMMON.contains(plain) || lower.chars().distinct().count() < 5) tooCommon();
        for (String word : CONTEXT) if (mostly(lower, word) || mostly(plain, word)) tooCommon();
        for (String value : personal) {
            if (value == null) continue;
            String word = value.toLowerCase(Locale.ROOT).split("@")[0].trim();
            if (word.length() >= 4 && mostly(lower, word)) tooCommon();
        }
    }

    private static boolean mostly(String password, String word) {
        return password.contains(word) && password.replace(word, "").replaceAll("[^\\p{L}]", "").length() < 6;
    }

    private static void tooCommon() {
        throw new ValidationException("This password is too common or easy to guess.");
    }

    private static Set<String> load() {
        try (var in = PasswordPolicy.class.getResourceAsStream("/common-passwords.txt");
             var reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            return reader.lines().collect(Collectors.toUnmodifiableSet());
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
