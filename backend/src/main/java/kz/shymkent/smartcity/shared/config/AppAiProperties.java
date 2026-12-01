package kz.shymkent.smartcity.shared.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Binds {@code app.ai.*} (see application.yml). The behavioral switch for whether AI
 *  features (assistant, complaint classifier, forecast narrative) use a real model or the
 *  deterministic offline fallback is simply whether {@link #apiKey} is blank -- blank ->
 *  fallback engine, see {@code ai.infrastructure.LlmChatClient}. This is deliberate: a
 *  thesis defense demo must never depend on a live external API call succeeding.
 *
 *  <p>{@link #provider} chooses which API {@code LlmChatClient} talks to when a key
 *  <em>is</em> set: {@code openai} (OpenAI Responses API), {@code gemini} or
 *  {@code anthropic}. The OpenAI key is read from OPENAI_API_KEY; other providers
 *  use AI_PROVIDER_API_KEY. No credentials belong in the browser. */
@ConfigurationProperties(prefix = "app.ai")
public class AppAiProperties {

    /** openai (default), gemini or anthropic. */
    private String provider = "openai";
    private String apiKey;
    private String openaiApiKey;
    /** Exact API endpoint; overridable only by a trusted server operator. */
    private String openaiBaseUrl = "https://api.openai.com/v1/responses";
    private String agentName = "Shymkent AI";
    /** Base for Google's Generative Language API (no trailing slash); model + method are appended. */
    private String geminiBaseUrl = "https://generativelanguage.googleapis.com/v1beta";
    /** Anthropic Messages API endpoint (full URL). */
    private String anthropicBaseUrl = "https://api.anthropic.com/v1/messages";
    /** Value of the required {@code anthropic-version} header (anthropic provider only). */
    private String anthropicVersion = "2023-06-01";
    /** Server-side model identifier; administrator can select a permitted OpenAI model. */
    private String chatModel = "gpt-4.1-mini";
    private String embeddingModel = "text-embedding-004";
    /** Ceiling on tokens the model may return per answer. */
    private int maxTokens = 1024;
    /** How many prior conversation turns (user + assistant messages combined) to replay
     *  to the model as context so follow-up questions work. */
    private int maxHistoryMessages = 10;

    public String getProvider() { return provider; }
    public void setProvider(String provider) { this.provider = provider; }
    public String getApiKey() { return apiKey; }
    public void setApiKey(String apiKey) { this.apiKey = apiKey; }
    public String getOpenaiApiKey() { return openaiApiKey; }
    public void setOpenaiApiKey(String openaiApiKey) { this.openaiApiKey = openaiApiKey; }
    public String getOpenaiBaseUrl() { return openaiBaseUrl; }
    public void setOpenaiBaseUrl(String openaiBaseUrl) { this.openaiBaseUrl = openaiBaseUrl; }
    public String getAgentName() { return agentName; }
    public void setAgentName(String agentName) { this.agentName = agentName; }
    /** OpenAI uses its own secret; the generic key remains compatible with Gemini/Claude. */
    public String getEffectiveApiKey() {
        return isOpenai() ? openaiApiKey : apiKey;
    }
    public boolean isOpenai() {
        return provider != null && "openai".equalsIgnoreCase(provider.trim());
    }
    public boolean isSupportedProvider() {
        return isOpenai() || isGemini() || "anthropic".equalsIgnoreCase(provider);
    }
    public String getGeminiBaseUrl() { return geminiBaseUrl; }
    public void setGeminiBaseUrl(String geminiBaseUrl) { this.geminiBaseUrl = geminiBaseUrl; }
    public String getAnthropicBaseUrl() { return anthropicBaseUrl; }
    public void setAnthropicBaseUrl(String anthropicBaseUrl) { this.anthropicBaseUrl = anthropicBaseUrl; }
    public String getAnthropicVersion() { return anthropicVersion; }
    public void setAnthropicVersion(String anthropicVersion) { this.anthropicVersion = anthropicVersion; }
    public String getChatModel() { return chatModel; }
    public void setChatModel(String chatModel) { this.chatModel = chatModel; }
    public String getEmbeddingModel() { return embeddingModel; }
    public void setEmbeddingModel(String embeddingModel) { this.embeddingModel = embeddingModel; }
    public int getMaxTokens() { return maxTokens; }
    public void setMaxTokens(int maxTokens) { this.maxTokens = maxTokens; }
    public int getMaxHistoryMessages() { return maxHistoryMessages; }
    public void setMaxHistoryMessages(int maxHistoryMessages) { this.maxHistoryMessages = maxHistoryMessages; }

    public boolean isConfigured() {
        String key = getEffectiveApiKey();
        return key != null && !key.isBlank();
    }

    public boolean isGemini() {
        return "gemini".equalsIgnoreCase(provider == null ? "" : provider.trim());
    }
}
