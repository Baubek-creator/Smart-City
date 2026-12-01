package kz.shymkent.smartcity.appointment.application;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** A booking nobody marked during the day becomes a no-show the next day. */
@Component
public class MissedAppointmentJob {

    private final JdbcTemplate jdbc;

    public MissedAppointmentJob(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Scheduled(cron = "0 15 * * * *")
    public void close() {
        jdbc.update("""
                UPDATE appt.appointments a SET status = 'NO_SHOW' FROM appt.time_slots s
                WHERE s.id = a.time_slot_id AND a.status = 'BOOKED' AND s.ends_at < now() - interval '24 hours'
                """);
    }
}
