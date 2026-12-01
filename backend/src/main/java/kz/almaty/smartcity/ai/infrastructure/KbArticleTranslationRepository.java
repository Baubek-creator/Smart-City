package kz.almaty.smartcity.ai.infrastructure;

import kz.almaty.smartcity.ai.domain.KbArticleTranslation;
import kz.almaty.smartcity.ai.domain.KbArticleTranslationId;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface KbArticleTranslationRepository extends JpaRepository<KbArticleTranslation, KbArticleTranslationId> {
    List<KbArticleTranslation> findByLanguage(String language);
}
