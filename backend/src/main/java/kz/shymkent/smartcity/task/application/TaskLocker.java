package kz.shymkent.smartcity.task.application;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** A task change may move its complaint, so the complaint is locked first. Same order everywhere, no deadlock. */
@Component
public class TaskLocker {

    private final JdbcTemplate jdbc;

    public TaskLocker(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void lock(UUID taskId) {
        jdbc.queryForList("SELECT 1 FROM complaint.complaints WHERE id = (SELECT complaint_id FROM task.tasks WHERE id = ?) FOR UPDATE", taskId);
        jdbc.queryForList("SELECT 1 FROM task.tasks WHERE id = ? FOR UPDATE", taskId);
    }
}
