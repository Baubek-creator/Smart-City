package kz.shymkent.smartcity.ai.infrastructure;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * {@code ai.conversation_messages} is {@code PARTITION BY RANGE (created_at)} with a
 * composite primary key {@code (id, created_at)} (see {@code V3__init_appt_ai_gis.sql})
 * -- a shape JPA/Hibernate maps awkwardly (a generated id that is only part of the key,
 * paired with a partitioning column). A plain {@link JdbcTemplate} DAO sidesteps that
 * entirely and is arguably the more honest fit for what is, by design, an
 * append-mostly log table rather than a managed aggregate.
 */
@Repository
public class ConversationMessageDao {

    private final JdbcTemplate jdbcTemplate;

    public ConversationMessageDao(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void insert(UUID sessionId, String role, String content, Double confidence) {
        jdbcTemplate.update(
                "insert into ai.conversation_messages (id, session_id, role, content, confidence, created_at) "
                        + "values (gen_random_uuid(), ?, ?, ?, ?, now())",
                sessionId, role, content, confidence);
    }

    public List<Map<String, Object>> findBySession(UUID sessionId) {
        return jdbcTemplate.queryForList(
                "select role, content, confidence, created_at from ai.conversation_messages "
                        + "where session_id = ? order by created_at asc",
                sessionId);
    }
}
