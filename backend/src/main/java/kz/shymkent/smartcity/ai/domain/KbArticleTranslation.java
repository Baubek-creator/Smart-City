package kz.shymkent.smartcity.ai.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

import java.util.UUID;

@Entity
@Table(name = "kb_article_translations", schema = "ai")
@IdClass(KbArticleTranslationId.class)
public class KbArticleTranslation {

    @Id
    @Column(name = "article_id")
    private UUID articleId;

    @Id
    private String language;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private String body;

    protected KbArticleTranslation() {
    }

    public UUID getArticleId() { return articleId; }
    public String getLanguage() { return language; }
    public String getTitle() { return title; }
    public String getBody() { return body; }
}
