package kz.shymkent.smartcity.notification.infrastructure;

import kz.shymkent.smartcity.auth.infrastructure.MfaSecretProtector;
import kz.shymkent.smartcity.notification.application.SendPasswordResetMail;
import kz.shymkent.smartcity.user.infrastructure.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class SmtpNotificationListenerTest {
    @Test
    void queuesProtectedResetMailWithTokenLifetime() {
        var jdbc = mock(JdbcTemplate.class);
        var cipher = mock(MfaSecretProtector.class);
        when(cipher.encrypt("user@example.test")).thenReturn("protected-address");
        when(cipher.encrypt(contains("token=one-time-token"))).thenReturn("protected-body");
        var listener = new SmtpNotificationListener(jdbc, cipher, mock(UserRepository.class), "https://example.test");
        listener.onReset(new SendPasswordResetMail("user@example.test", "one-time-token"));
        verify(jdbc).update(contains("INSERT INTO notify.mail_outbox"), eq("protected-address"),
                contains("Password reset"), eq("protected-body"), eq(30));
    }
}
