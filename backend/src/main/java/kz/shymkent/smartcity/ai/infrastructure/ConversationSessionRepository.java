package kz.shymkent.smartcity.ai.infrastructure;

import kz.shymkent.smartcity.ai.domain.ConversationSession;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ConversationSessionRepository extends JpaRepository<ConversationSession, UUID> {
}
