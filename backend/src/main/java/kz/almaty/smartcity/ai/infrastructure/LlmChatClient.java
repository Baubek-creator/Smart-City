package kz.almaty.smartcity.ai.infrastructure;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import kz.almaty.smartcity.shared.config.AppAiProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Thin, defensive wrapper around a chat LLM, used by both {@code CategorizeComplaintUseCase}
 * (mini-project #7) and {@code AskAssistantUseCase} (mini-project #2) when a real API key is
 * configured ({@code app.ai.api-key}). The provider is chosen by {@code app.ai.provider}:
 * {@code openai} (Responses API, default), {@code gemini} (Google) or
 * {@code anthropic} (Claude Messages API).
 *
 * <p>Raw {@link HttpClient} rather than a vendor SDK on purpose: this project is a modular
 * monolith with a deliberately small dependency surface, each call is a single POST, and
 * every failure path already collapses to {@link Optional#empty()}.
 *
 * <p><b>Never throws.</b> Every failure mode (no API key, network error, timeout, HTTP
 * error, safety block / refusal, malformed response) resolves to {@link Optional#empty()}
 * so callers always have a deterministic fallback path -- a live thesis defense demo must
 * keep working even with no internet access or an expired/unset key. A short 12s timeout
 * keeps a flaky network from ever hanging the request.
 */
@Component
public class LlmChatClient {

    private static final Logger log = LoggerFactory.getLogger(LlmChatClient.class);

    private final AppAiProperties properties;
    private final java.util.concurrent.Semaphore capacity = new java.util.concurrent.Semaphore(3, true);
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    private final kz.almaty.smartcity.shared.security.OutboundAllowlist allowlist;

    public LlmChatClient(AppAiProperties properties, ObjectMapper objectMapper,
                         kz.almaty.smartcity.shared.security.OutboundAllowlist allowlist) {
        this.allowlist = allowlist;
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    public boolean isAvailable() {
        return properties.isConfigured() && properties.isSupportedProvider();
    }

    /** One user turn, no history. {@code jsonMode} asks the model for a raw JSON object
     *  (used by the classifier); otherwise a plain natural-language answer. */
    public Optional<String> complete(String systemPrompt, String userPrompt, boolean jsonMode) {
        return completeConversation(systemPrompt, List.of(), userPrompt, jsonMode);
    }

    /** A single conversational turn: {@code priorTurns} (chronological order, oldest
     *  first) plus the current {@code userPrompt} as the final user message. Used by the
     *  assistant so follow-up questions have context. */
    public Optional<String> completeConversation(String systemPrompt, List<Turn> priorTurns,
                                                 String userPrompt, boolean jsonMode) {
        if (!isAvailable()) {
            return Optional.empty();
        }
        if (!capacity.tryAcquire()) return Optional.empty();
        List<Turn> turns = new ArrayList<>(sanitizeAlternating(priorTurns));
        turns.add(new Turn("user", userPrompt));
        try {
            if (properties.isOpenai()) return callOpenAi(systemPrompt, turns, jsonMode);
            if (properties.isGemini()) return callGemini(systemPrompt, turns, jsonMode);
            return callAnthropic(systemPrompt, turns, jsonMode);
        } catch (Exception e) {
            // Deliberately broad: network errors, timeouts, malformed JSON, anything --
            // all mean "AI provider unavailable right now", never a request failure.
            log.warn("LLM call failed -- using local fallback (details omitted).");
            return Optional.empty();
        } finally {
            capacity.release();
        }
    }

    /** Force strict user/assistant alternation starting with user and ending with
     *  assistant, so the caller can safely append one more user turn. Any turn that would
     *  break the pattern (or is blank) is dropped -- worst case history is just shorter. */
    private static List<Turn> sanitizeAlternating(List<Turn> priorTurns) {
        List<Turn> out = new ArrayList<>();
        String expected = "user";
        for (Turn t : priorTurns) {
            if (t == null || t.content() == null || t.content().isBlank() || !expected.equals(t.role())) {
                continue;
            }
            out.add(t);
            expected = expected.equals("user") ? "assistant" : "user";
        }
        if (!out.isEmpty() && "assistant".equals(expected)) {
            out.remove(out.size() - 1); // ended on a user turn -> drop it
        }
        return out;
    }

    // --- OpenAI Responses API ------------------------------------------------------------

    /** Uses the modern Responses API rather than the discontinued Assistants API.
     *  History stays in our authenticated database; store=false prevents creating a
     *  retained API-side response history. No tool calls are enabled, so the assistant
     *  cannot mutate citizen records, book appointments, or execute arbitrary actions. */
    private Optional<String> callOpenAi(String systemPrompt, List<Turn> turns, boolean jsonMode) throws Exception {
        List<Map<String, String>> input = new ArrayList<>();
        for (Turn turn : turns) {
            input.add(Map.of("role", turn.role(), "content", turn.content()));
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", properties.getChatModel());
        body.put("instructions", jsonMode
                ? systemPrompt + "\nReturn exactly one valid JSON object; no markdown and no surrounding prose."
                : systemPrompt);
        body.put("input", input);
        body.put("max_output_tokens", properties.getMaxTokens());
        body.put("store", false);
        if (jsonMode) {
            body.put("text", Map.of("format", Map.of("type", "json_object")));
        }

        HttpRequest request = HttpRequest.newBuilder(allowlist.uri(properties.getOpenaiBaseUrl()))
                .timeout(Duration.ofSeconds(12))
                .header("Authorization", "Bearer " + properties.getEffectiveApiKey())
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            // Never log response bodies: they can contain sensitive citizen information.
            log.warn("OpenAI API returned HTTP {} -- using local fallback.", response.statusCode());
            return Optional.empty();
        }
        JsonNode root = objectMapper.readTree(response.body());
        if (!"completed".equals(root.path("status").asText())) return Optional.empty();
        StringBuilder text = new StringBuilder();
        for (JsonNode item : root.path("output")) {
            if (!"message".equals(item.path("type").asText())) continue;
            for (JsonNode content : item.path("content")) {
                if ("refusal".equals(content.path("type").asText())) return Optional.empty();
                if ("output_text".equals(content.path("type").asText())) {
                    text.append(content.path("text").asText());
                }
            }
        }
        return finish(text.toString(), jsonMode);
    }

    // --- Google Gemini -----------------------------------------------------------------

    private Optional<String> callGemini(String systemPrompt, List<Turn> turns, boolean jsonMode) throws Exception {
        List<Map<String, Object>> contents = new ArrayList<>();
        for (Turn t : turns) {
            String role = "assistant".equals(t.role()) ? "model" : "user";
            contents.add(Map.of("role", role, "parts", List.of(Map.of("text", t.content()))));
        }
        Map<String, Object> generationConfig = new LinkedHashMap<>();
        generationConfig.put("maxOutputTokens", properties.getMaxTokens());
        generationConfig.put("temperature", 0.2);
        if (jsonMode) {
            generationConfig.put("responseMimeType", "application/json");
        }

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("systemInstruction", Map.of("parts", List.of(Map.of("text", systemPrompt))));
        body.put("contents", contents);
        body.put("generationConfig", generationConfig);

        String url = properties.getGeminiBaseUrl() + "/models/" + properties.getChatModel() + ":generateContent";
        HttpRequest request = HttpRequest.newBuilder(allowlist.uri(url))
                .timeout(Duration.ofSeconds(12))
                .header("x-goog-api-key", properties.getEffectiveApiKey())
                .header("content-type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            log.warn("Gemini API returned HTTP {} -- using fallback.", response.statusCode());
            return Optional.empty();
        }
        JsonNode root = objectMapper.readTree(response.body());
        JsonNode blockReason = root.path("promptFeedback").path("blockReason");
        if (!blockReason.isMissingNode() && !blockReason.asText().isBlank()) {
            log.warn("Gemini blocked the prompt ({}) -- falling back to the local engine.", blockReason.asText());
            return Optional.empty();
        }
        StringBuilder text = new StringBuilder();
        for (JsonNode part : root.path("candidates").path(0).path("content").path("parts")) {
            text.append(part.path("text").asText());
        }
        return finish(text.toString(), jsonMode);
    }

    // --- Anthropic Claude ------------------------------------------------------------

    private Optional<String> callAnthropic(String systemPrompt, List<Turn> turns, boolean jsonMode) throws Exception {
        List<Map<String, String>> messages = new ArrayList<>();
        for (Turn t : turns) {
            messages.add(Map.of("role", t.role(), "content", t.content()));
        }
        String system = jsonMode
                ? systemPrompt + " Return ONLY a single raw JSON object -- no markdown code fences, no prose."
                : systemPrompt;

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", properties.getChatModel());
        body.put("max_tokens", properties.getMaxTokens());
        body.put("system", system);
        body.put("messages", messages);

        HttpRequest request = HttpRequest.newBuilder(allowlist.uri(properties.getAnthropicBaseUrl()))
                .timeout(Duration.ofSeconds(12))
                .header("x-api-key", properties.getEffectiveApiKey())
                .header("anthropic-version", properties.getAnthropicVersion())
                .header("content-type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            log.warn("Claude API returned HTTP {} -- using fallback.", response.statusCode());
            return Optional.empty();
        }
        JsonNode root = objectMapper.readTree(response.body());
        if ("refusal".equals(root.path("stop_reason").asText())) {
            log.warn("Claude declined the request (stop_reason=refusal) -- falling back to the local engine.");
            return Optional.empty();
        }
        StringBuilder text = new StringBuilder();
        for (JsonNode block : root.path("content")) {
            if ("text".equals(block.path("type").asText())) {
                text.append(block.path("text").asText());
            }
        }
        return finish(text.toString(), jsonMode);
    }

    private Optional<String> finish(String raw, boolean jsonMode) {
        String answer = jsonMode ? stripCodeFences(raw) : raw.strip();
        return answer.isBlank() ? Optional.empty() : Optional.of(answer);
    }

    private static String stripCodeFences(String s) {
        String t = s.strip();
        if (t.startsWith("```")) {
            int firstNl = t.indexOf('\n');
            if (firstNl > 0) {
                t = t.substring(firstNl + 1);
            }
            if (t.endsWith("```")) {
                t = t.substring(0, t.length() - 3);
            }
        }
        return t.strip();
    }

    private static String abbreviate(String s) {
        if (s == null) {
            return "";
        }
        return s.length() <= 300 ? s : s.substring(0, 300) + "...";
    }

    /** One replayed conversation message. {@code role} is {@code "user"} or {@code "assistant"}. */
    public record Turn(String role, String content) {
    }
}
