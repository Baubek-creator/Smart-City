package kz.almaty.smartcity.auth.infrastructure;

import kz.almaty.smartcity.shared.exception.ValidationException;
import kz.almaty.smartcity.shared.security.OutboundAllowlist;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.function.Function;

/**
 * Rejects passwords that appear in known breaches (ASVS 6.2.12), using the k-anonymity
 * range API of Have I Been Pwned: only the first 5 hex characters of the SHA-1 of the
 * password leave the server, padded responses hide which prefix was asked. SHA-1 is the
 * lookup key of that data set here, not a protection mechanism; stored passwords use Argon2id.
 *
 * <p>If the service cannot be reached, the local list in {@code PasswordPolicy} still applies
 * and the event is logged; {@code fail-closed: true} refuses the password instead.
 */
@Component
public class BreachedPasswords {

    private static final Logger log = LoggerFactory.getLogger(BreachedPasswords.class);
    private final boolean enabled;
    private final boolean failClosed;
    private final String baseUrl;
    private final OutboundAllowlist allowlist;
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();
    private Function<String, String> lookup = this::fetchRange;

    public BreachedPasswords(@Value("${app.security.breached-passwords.enabled:true}") boolean enabled,
                             @Value("${app.security.breached-passwords.fail-closed:false}") boolean failClosed,
                             @Value("${app.security.breached-passwords.url:https://api.pwnedpasswords.com/range/}") String baseUrl,
                             OutboundAllowlist allowlist) {
        this.enabled = enabled;
        this.failClosed = failClosed;
        this.baseUrl = baseUrl;
        this.allowlist = allowlist;
    }

    /** For tests: replaces the network lookup of a 5-character prefix. */
    void lookupWith(Function<String, String> replacement) {
        this.lookup = replacement;
    }

    public void check(String password) {
        if (!enabled || password == null) return;
        String hash = sha1(password);
        String prefix = hash.substring(0, 5);
        String suffix = hash.substring(5);
        String body;
        try {
            body = lookup.apply(prefix);
        } catch (RuntimeException e) {
            log.warn("Breached password check unavailable: {}", e.getClass().getSimpleName());
            if (failClosed) throw new ValidationException("The password cannot be checked right now. Try again later.");
            return;
        }
        for (String line : body.split("\r?\n")) {
            int colon = line.indexOf(':');
            if (colon == 40 - 5 && line.regionMatches(true, 0, suffix, 0, suffix.length())
                    && !line.substring(colon + 1).trim().equals("0")) {
                throw new ValidationException("This password appeared in a data breach. Choose another one.");
            }
        }
    }

    private String fetchRange(String prefix) {
        try {
            HttpRequest request = HttpRequest.newBuilder(allowlist.uri(baseUrl + prefix))
                    .timeout(Duration.ofSeconds(4))
                    .header("Add-Padding", "true")
                    .header("User-Agent", "SmartAlmaty-password-check")
                    .GET().build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) throw new IllegalStateException("HTTP " + response.statusCode());
            return response.body();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String sha1(String value) {
        try {
            return HexFormat.of().withUpperCase()
                    .formatHex(MessageDigest.getInstance("SHA-1").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
