package kz.shymkent.smartcity.ai.infrastructure;

import kz.shymkent.smartcity.ai.domain.KbArticle;
import kz.shymkent.smartcity.ai.domain.KbArticleStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface KbArticleRepository extends JpaRepository<KbArticle, UUID> {
    List<KbArticle> findByStatus(KbArticleStatus status);
}
