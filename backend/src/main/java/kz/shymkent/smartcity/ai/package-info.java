/**
 * Phase 8 — AI Assistant.
 *
 * <p>RAG-grounded citizen Q&A and complaint-categorization suggestions. In-process module calling an LLM provider directly, retrieval via pgvector in the same database.
 *
 * <p><b>Status: not yet implemented in this pass.</b> The folder structure below is
 * complete and matches the roadmap exactly; see {@code CONTINUATION.md} at the repo
 * root for the recommended build order. Each sub-package's {@code package-info.java}
 * lists the specific classes the roadmap calls for in that layer.
 *
 * <ul>
 *   <li>{@code domain} — KnowledgeBaseArticle (Draft -> Reviewed -> Published), ConversationSession invariants.</li>
 *   <li>{@code application} — AskAssistantUseCase, CategorizeComplaintUseCase (suggestion-only — deliberately never injects complaint.infrastructure, a compile-time module-boundary guarantee enforced by ArchUnit), CurateArticleUseCase, EmbedArticleUseCase.</li>
 *   <li>{@code infrastructure} — LlmProviderClient (REST client, provider swappable via Strategy interface), PgVectorRetrievalAdapter (cosine-similarity query against ai.kb_article_embeddings).</li>
 *   <li>{@code presentation} — AiController: POST /api/ai/conversations/{id}/messages, POST /api/ai/categorize-suggestion, KB article CRUD + review/publish workflow.</li>
 * </ul>
 */
package kz.shymkent.smartcity.ai;
