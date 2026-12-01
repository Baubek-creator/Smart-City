package kz.shymkent.smartcity.ai.domain;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

/** Composite key class for {@link KbArticleTranslation}, matching
 *  {@code ai.kb_article_translations}'s {@code PRIMARY KEY (article_id, language)}. */
public class KbArticleTranslationId implements Serializable {

    private UUID articleId;
    private String language;

    public KbArticleTranslationId() {
    }

    public KbArticleTranslationId(UUID articleId, String language) {
        this.articleId = articleId;
        this.language = language;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof KbArticleTranslationId that)) return false;
        return Objects.equals(articleId, that.articleId) && Objects.equals(language, that.language);
    }

    @Override
    public int hashCode() {
        return Objects.hash(articleId, language);
    }
}
