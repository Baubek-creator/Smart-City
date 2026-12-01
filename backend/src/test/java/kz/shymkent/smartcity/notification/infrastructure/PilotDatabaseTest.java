package kz.shymkent.smartcity.notification.infrastructure;

import java.util.UUID;
import kz.shymkent.smartcity.auth.infrastructure.MfaSecretProtector;
import kz.shymkent.smartcity.auth.infrastructure.RequestBudget;
import kz.shymkent.smartcity.notification.application.SendEmailVerificationMail;
import kz.shymkent.smartcity.user.infrastructure.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.transaction.support.TransactionTemplate;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Use a dedicated, empty test database with V17 and V18 installed. */
@EnabledIfEnvironmentVariable(named="PILOT_TEST_JDBC_URL", matches=".+")
class PilotDatabaseTest {
    private final DriverManagerDataSource db = new DriverManagerDataSource(
            System.getenv("PILOT_TEST_JDBC_URL"), System.getenv("PGUSER"), System.getenv("PGPASSWORD"));
    private final JdbcTemplate jdbc = new JdbcTemplate(db);
    private final TransactionTemplate tx = new TransactionTemplate(new DataSourceTransactionManager(db));

    @Test
    void independentLimitersShareOneBudget() {
        var key = UUID.randomUUID().toString();
        var first = new RequestBudget(jdbc);
        var second = new RequestBudget(new JdbcTemplate(db));
        assertTrue(first.consume("/test",key,2));
        assertTrue(second.consume("/test",key,2));
        assertFalse(first.consume("/test",key,2));
    }

    @Test
    void committedMailSurvivesFailedWorkerAndRollbackCreatesNoMail() {
        var env = new MockEnvironment();
        env.setActiveProfiles("prod");
        var cipher = new MfaSecretProtector(java.util.Base64.getEncoder().encodeToString(new byte[32]), env);
        var listener = new SmtpNotificationListener(jdbc, cipher, mock(UserRepository.class), "https://example.test");
        var event = new SendEmailVerificationMail("user@example.test","synthetic-token");
        assertEquals(0, count());
        tx.executeWithoutResult(s -> { listener.onVerifyEmail(event); s.setRollbackOnly(); });
        assertEquals(0, count());
        tx.executeWithoutResult(s -> listener.onVerifyEmail(event));
        var broken = mock(JavaMailSender.class);
        doThrow(new MailSendException("test outage")).when(broken).send(any(SimpleMailMessage.class));
        tx.executeWithoutResult(s -> new OutboxDelivery(jdbc,cipher,broken,"from@example.test").deliver());
        assertEquals(1, jdbc.queryForObject("SELECT attempts FROM notify.mail_outbox", Integer.class));
        jdbc.update("UPDATE notify.mail_outbox SET retry_at=now()");
        var restored = mock(JavaMailSender.class);
        tx.executeWithoutResult(s -> new OutboxDelivery(new JdbcTemplate(db),cipher,restored,"from@example.test").deliver());
        var message = org.mockito.ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(restored).send(message.capture());
        assertArrayEquals(new String[]{"user@example.test"}, message.getValue().getTo());
        assertTrue(message.getValue().getText().contains("synthetic-token"));
        assertEquals(0, count());
    }

    private int count() {
        return jdbc.queryForObject("SELECT count(*) FROM notify.mail_outbox", Integer.class);
    }
}
