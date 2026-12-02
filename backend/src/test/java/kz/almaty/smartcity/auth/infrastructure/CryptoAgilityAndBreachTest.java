package kz.almaty.smartcity.auth.infrastructure;

import kz.almaty.smartcity.shared.exception.ValidationException;
import kz.almaty.smartcity.shared.security.OutboundAllowlist;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

class CryptoAgilityAndBreachTest {

    private static String key(int fill) {
        byte[] k = new byte[32];
        java.util.Arrays.fill(k, (byte) fill);
        return Base64.getEncoder().encodeToString(k);
    }

    @Test
    void rotatedMfaKeyStillReadsOldValuesAndMarksThemForReEncryption() {
        var env = new MockEnvironment();
        env.setActiveProfiles("prod");
        var old = new MfaSecretProtector(key(1), env);
        String stored = old.encrypt("JBSWY3DPEHPK3PXP");
        var rotated = new MfaSecretProtector(key(2), key(1), env);
        assertEquals("JBSWY3DPEHPK3PXP", rotated.decrypt(stored));
        assertFalse(rotated.isCurrent(stored));
        String again = rotated.encrypt(rotated.decrypt(stored));
        assertTrue(rotated.isCurrent(again));
        assertThrows(IllegalStateException.class, () -> new MfaSecretProtector(key(3), env).decrypt(again));
    }

    @Test
    void breachedPasswordIsRefusedAndOnlyAPrefixIsLookedUp() {
        var checker = new BreachedPasswords(true, false, "https://api.pwnedpasswords.com/range/",
                new OutboundAllowlist("api.pwnedpasswords.com"));
        var asked = new StringBuilder();
        // SHA-1("correct horse battery staple") = ABF7A + AD6438836DBE526AA231ABDE2D0EEF74D42
        checker.lookupWith(prefix -> {
            asked.append(prefix);
            return "AD6438836DBE526AA231ABDE2D0EEF74D42:3\r\n0000000000000000000000000000000000A:0";
        });
        assertThrows(ValidationException.class, () -> checker.check("correct horse battery staple"));
        assertEquals(5, asked.length());
        assertDoesNotThrow(() -> checker.check("a different long passphrase"));
    }

    @Test
    void unreachableServiceFailsOpenOrClosedAsConfigured() {
        var open = new BreachedPasswords(true, false, "https://api.pwnedpasswords.com/range/", new OutboundAllowlist("api.pwnedpasswords.com"));
        open.lookupWith(p -> { throw new IllegalStateException("offline"); });
        assertDoesNotThrow(() -> open.check("any long passphrase here"));
        var closed = new BreachedPasswords(true, true, "https://api.pwnedpasswords.com/range/", new OutboundAllowlist("api.pwnedpasswords.com"));
        closed.lookupWith(p -> { throw new IllegalStateException("offline"); });
        assertThrows(ValidationException.class, () -> closed.check("any long passphrase here"));
    }

    @Test
    void outboundAllowlistRefusesOtherHostsPortsAndPlainHttp() {
        var list = new OutboundAllowlist("api.openai.com");
        assertDoesNotThrow(() -> list.uri("https://api.openai.com/v1/responses"));
        assertThrows(IllegalStateException.class, () -> list.uri("https://evil.example/v1"));
        assertThrows(IllegalStateException.class, () -> list.uri("http://api.openai.com/v1"));
        assertThrows(IllegalStateException.class, () -> list.uri("https://api.openai.com:8443/v1"));
        assertThrows(IllegalStateException.class, () -> list.uri("https://user@api.openai.com/v1"));
    }

    @Test
    void totpAcceptsOnlyTheCurrentThirtySecondStep() throws Exception {
        var props = new kz.almaty.smartcity.shared.config.AppSecurityProperties();
        var totp = new TotpService(props);
        String secret = totp.generateSecret();
        long now = System.currentTimeMillis() / 1000 / 30;
        var gen = new dev.samstevens.totp.code.DefaultCodeGenerator();
        String current = gen.generate(secret, now);
        String previous = gen.generate(secret, now - 1);
        String next = gen.generate(secret, now + 1);
        if (System.currentTimeMillis() / 1000 / 30 != now) return; // crossed a step boundary while preparing
        assertTrue(totp.matchingStep(secret, current).isPresent());
        if (!previous.equals(current)) assertTrue(totp.matchingStep(secret, previous).isEmpty());
        if (!next.equals(current)) assertTrue(totp.matchingStep(secret, next).isEmpty());
    }
}
