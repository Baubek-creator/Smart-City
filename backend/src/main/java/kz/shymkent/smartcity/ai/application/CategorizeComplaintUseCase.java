package kz.shymkent.smartcity.ai.application;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import kz.shymkent.smartcity.ai.domain.Urgency;
import kz.shymkent.smartcity.ai.infrastructure.LlmChatClient;
import kz.shymkent.smartcity.ai.infrastructure.RuleBasedComplaintClassifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

/**
 * Mini-project #7 (AI auto-analysis): given a citizen's free-text complaint, suggests a
 * category, department routing hint (via the category's default department --
 * resolved by the caller, {@code complaint.application.SubmitComplaintUseCase}, not
 * here) and urgency. Suggestion-only: never touches {@code complaint.infrastructure} or
 * any repository -- it is a pure function over the strings it is given, which is what
 * keeps the {@code ai -> complaint} dependency direction one-way (see
 * {@code ai/application/package-info.java} and {@code SmartShymkentApplication}'s module
 * boundary note).
 *
 * <p>Tries a real LLM first when {@code app.ai.api-key} is configured, and always falls
 * back to {@link RuleBasedComplaintClassifier} -- silently and instantly -- if the LLM is
 * unavailable, mis-configured, or errors. Every response says which path produced it
 * ({@code method}) so this is never hidden from staff reviewing the suggestion.
 */
@Service
public class CategorizeComplaintUseCase {

    private static final Logger log = LoggerFactory.getLogger(CategorizeComplaintUseCase.class);
    private static final List<String> KNOWN_CATEGORY_CODES =
            List.of("ROAD_SURFACE", "STREET_LIGHTING", "WASTE_COLLECTION", "WATER_SUPPLY", "EDUCATION_SERVICES", "OTHER");

    private static final String SYSTEM_PROMPT = """
            You triage citizen complaints for the city of Shymkent. Given a complaint's title \
            and description (which may be in Kazakh, Russian, or English), respond with ONLY a \
            JSON object with exactly these fields: "categoryCode" (one of ROAD_SURFACE, \
            STREET_LIGHTING, WASTE_COLLECTION, WATER_SUPPLY, EDUCATION_SERVICES, OTHER), "urgency" (one of LOW, \
            MEDIUM, HIGH, CRITICAL), "confidence" (a number from 0 to 1), and "rationale" (a \
            short explanation in the same language as the complaint). No other text.""";

    private final RuleBasedComplaintClassifier ruleBasedClassifier;
    private final LlmChatClient chatClient;
    private final ObjectMapper objectMapper;

    public CategorizeComplaintUseCase(RuleBasedComplaintClassifier ruleBasedClassifier, LlmChatClient chatClient,
                                       ObjectMapper objectMapper) {
        this.ruleBasedClassifier = ruleBasedClassifier;
        this.chatClient = chatClient;
        this.objectMapper = objectMapper;
    }

    public ComplaintCategorySuggestion suggest(String title, String description) {
        if (chatClient.isAvailable()) {
            Optional<ComplaintCategorySuggestion> llmResult = tryLlm(title, description);
            if (llmResult.isPresent()) {
                return llmResult.get();
            }
        }
        return ruleBasedClassifier.classify(title, description);
    }

    private Optional<ComplaintCategorySuggestion> tryLlm(String title, String description) {
        String userPrompt = "Title: " + safe(title) + "\nDescription: " + safe(description);
        return chatClient.complete(SYSTEM_PROMPT, userPrompt, true).flatMap(raw -> {
            try {
                JsonNode node = objectMapper.readTree(raw);
                String categoryCode = node.path("categoryCode").asText("OTHER").toUpperCase();
                if (!KNOWN_CATEGORY_CODES.contains(categoryCode)) {
                    categoryCode = "OTHER";
                }
                Urgency urgency;
                try {
                    urgency = Urgency.valueOf(node.path("urgency").asText("MEDIUM").toUpperCase());
                } catch (IllegalArgumentException ex) {
                    urgency = Urgency.MEDIUM;
                }
                double confidence = Math.max(0, Math.min(1, node.path("confidence").asDouble(0.6)));
                String rationale = node.path("rationale").asText("Classified by AI model.");
                return Optional.of(new ComplaintCategorySuggestion(
                        categoryCode, urgency, confidence, List.of(), "LLM", rationale));
            } catch (Exception e) {
                log.warn("Could not parse LLM classification response, falling back: {}", e.toString());
                return Optional.empty();
            }
        });
    }

    private String safe(String s) {
        return s == null ? "" : s;
    }
}
