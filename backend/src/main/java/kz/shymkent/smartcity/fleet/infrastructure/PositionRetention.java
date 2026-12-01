package kz.shymkent.smartcity.fleet.infrastructure;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Deletes old GPS history. Off by default: set FLEET_RETENTION_DAYS to enable it. */
@Component
@ConditionalOnExpression("${app.fleet.retention-days:0} > 0")
public class PositionRetention {

    private final JdbcTemplate jdbc;
    private final int days;

    public PositionRetention(JdbcTemplate jdbc, @Value("${app.fleet.retention-days}") int days) {
        this.jdbc = jdbc;
        this.days = days;
    }

    @Scheduled(cron = "0 30 3 * * *")
    public void purge() {
        jdbc.update("DELETE FROM fleet.vehicle_positions WHERE recorded_at < now() - ? * interval '1 day'", days);
    }
}
