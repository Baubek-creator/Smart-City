package kz.shymkent.smartcity.auth.domain;

import kz.shymkent.smartcity.shared.exception.ValidationException;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class PasswordPolicyTest {
    @ParameterizedTest
    @ValueSource(strings = {"correct horse battery staple", "тёплый вечер у фонтана", "839201748392", "Kite-lamp-77-river"})
    void longUnusualPasswordsNeedNoSpecialCharacters(String password) {
        assertDoesNotThrow(() -> PasswordPolicy.validate(password));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Password1!", "Password1234", "P@ssw0rd2026!", "Qwerty123456!", "Shymkent2026!", "SmartShymkent1!", "aaaaaaaaaaaa", "unbelievable", "Шымкент2026!!"})
    void commonAndContextPasswordsAreRefused(String password) {
        assertThrows(ValidationException.class, () -> PasswordPolicy.validate(password));
    }

    @org.junit.jupiter.api.Test
    void ownAddressIsRefused() {
        assertThrows(ValidationException.class, () -> PasswordPolicy.validate("aigerim.k-2026", "aigerim.k@example.kz"));
    }
}
