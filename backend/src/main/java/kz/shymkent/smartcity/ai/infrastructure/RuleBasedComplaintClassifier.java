package kz.shymkent.smartcity.ai.infrastructure;

import kz.shymkent.smartcity.ai.application.ComplaintCategorySuggestion;
import kz.shymkent.smartcity.ai.domain.Urgency;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Deterministic, offline, zero-dependency fallback classifier (mini-project #7). Keyword
 * dictionaries cover Kazakh, Russian, and English -- the three languages this platform
 * supports throughout (see {@code shared.valueobject.Language}). Deliberately simple
 * substring matching rather than a stemmer/tokenizer: fully explainable (every match is
 * traceable to a literal keyword, shown to staff as {@code matchedKeywords}), which matters
 * more for a municipal triage tool than marginal recall -- and it never needs a model
 * download, GPU, or network call, so it always works during a live demo.
 *
 * <p>Category codes below MUST stay in sync with {@code V7__seed_reference_data.sql} /
 * {@code V8__seed_ai_fleet_opendata.sql}'s {@code org.categories} rows.
 */
@Component
public class RuleBasedComplaintClassifier {

    private static final Map<String, List<String>> CATEGORY_KEYWORDS = new LinkedHashMap<>();
    private static final List<String> CRITICAL_KEYWORDS = List.of(
            "авария", "апат", "emergency", "прорыв", "жарылыс", "explosion", "пожар", "өрт", "fire",
            "электр тогы", "оголенный провод", "exposed wire", "газ иіс", "запах газа", "gas leak");
    private static final List<String> HIGH_KEYWORDS = List.of(
            "срочно", "жедел", "urgent", "опасно", "қауіпті", "dangerous", "течет", "ағып жатыр", "leaking",
            "нет воды", "су жоқ", "no water", "открытый люк", "ашық люк", "open manhole");

    static {
        CATEGORY_KEYWORDS.put("EDUCATION_SERVICES", List.of(
                "зачисление в школу", "школьное питание", "очередь в детский сад",
                "мектепке қабылдау", "балабақша кезегі", "school enrollment", "school meals", "kindergarten admission"));
        CATEGORY_KEYWORDS.put("ROAD_SURFACE", List.of(
                "яма", "ямы", "шұңқыр", "шұңқырлар", "pothole", "дорога", "жол", "road", "асфальт", "asphalt",
                "трещина", "жарық", "crack"));
        CATEGORY_KEYWORDS.put("STREET_LIGHTING", List.of(
                "фонарь", "шам", "streetlight", "light", "освещение", "жарық беру", "lighting", "не горит",
                "жанбайды", "not working"));
        CATEGORY_KEYWORDS.put("WASTE_COLLECTION", List.of(
                "мусор", "қоқыс", "garbage", "waste", "trash", "контейнер", "бак", "bin", "не вывозят",
                "шығармайды", "not collected"));
        CATEGORY_KEYWORDS.put("WATER_SUPPLY", List.of(
                "вода", "су", "water", "водопровод", "құбыр", "pipe", "течет", "ағып", "leak", "прорыв трубы",
                "құбыр жарылды", "burst pipe"));
    }

    public ComplaintCategorySuggestion classify(String title, String description) {
        String text = normalize((title == null ? "" : title) + " " + (description == null ? "" : description));

        String bestCategory = "OTHER";
        int bestScore = 0;
        List<String> bestMatches = List.of();

        for (Map.Entry<String, List<String>> entry : CATEGORY_KEYWORDS.entrySet()) {
            List<String> matched = new ArrayList<>();
            for (String keyword : entry.getValue()) {
                if (text.contains(keyword)) {
                    matched.add(keyword);
                }
            }
            if (matched.size() > bestScore) {
                bestScore = matched.size();
                bestCategory = entry.getKey();
                bestMatches = matched;
            }
        }

        Urgency urgency = urgencyOf(text);
        double confidence = bestScore == 0 ? 0.2 : Math.min(0.5 + 0.15 * bestScore, 0.95);
        String rationale = bestScore == 0
                ? "No known keywords matched; routed to a general category for manual triage."
                : "Matched keyword(s): " + String.join(", ", bestMatches) + ".";

        return new ComplaintCategorySuggestion(bestCategory, urgency, confidence, bestMatches, "RULE_BASED", rationale);
    }

    private Urgency urgencyOf(String normalizedText) {
        for (String keyword : CRITICAL_KEYWORDS) {
            if (normalizedText.contains(keyword)) {
                return Urgency.CRITICAL;
            }
        }
        for (String keyword : HIGH_KEYWORDS) {
            if (normalizedText.contains(keyword)) {
                return Urgency.HIGH;
            }
        }
        return normalizedText.trim().length() < 25 ? Urgency.LOW : Urgency.MEDIUM;
    }

    private String normalize(String text) {
        return text.toLowerCase(Locale.forLanguageTag("ru")).trim();
    }
}
