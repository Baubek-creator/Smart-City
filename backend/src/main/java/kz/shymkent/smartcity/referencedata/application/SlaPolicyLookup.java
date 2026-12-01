package kz.shymkent.smartcity.referencedata.application;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

/** Published deadline of a category, then of a department, then the configured default. */
@Service
public class SlaPolicyLookup {

    private final JdbcTemplate jdbc;
    private final int defaultHours;

    public SlaPolicyLookup(JdbcTemplate jdbc, @Value("${app.sla.default-hours:72}") int defaultHours) {
        this.jdbc = jdbc;
        this.defaultHours = defaultHours;
    }

    public Instant dueAt(UUID categoryId, UUID departmentId, Instant from) {
        var hours = jdbc.queryForList("""
                SELECT resolution_hours FROM org.sla_policies
                WHERE category_id = ? OR (category_id IS NULL AND department_id = ?)
                ORDER BY (category_id IS NOT NULL) DESC LIMIT 1
                """, Integer.class, categoryId, departmentId);
        return from.plus(hours.isEmpty() ? defaultHours : hours.getFirst(), ChronoUnit.HOURS);
    }
}
