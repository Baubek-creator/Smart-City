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

    // Every entry is matched against whole words. A trailing * allows an ending, so "дорожн*"
    // covers "дорожное" while "яма" never matches inside "прямая". Several words form a phrase.
    private static final Map<String, List<String>> CATEGORY_KEYWORDS = new LinkedHashMap<>();
    private static final List<String> CRITICAL_KEYWORDS = List.of(
            "авари*", "апат*", "emergency", "прорыв*", "прорв*", "лопнул*", "жарылыс*", "explosion", "пожар*", "өрт", "өртен*", "fire",
            "электр тог*", "оголен* провод*", "оголён* провод*", "exposed wire*", "газ иіс*", "запах* газ*", "пахнет газом", "gas leak", "burst");
    private static final List<String> HIGH_KEYWORDS = List.of(
            "срочно", "жедел", "urgent*", "опасн*", "қауіпті", "dangerous", "течет", "течёт", "ағып жатыр", "leaking", "нет воды", "су жоқ", "no water", "открыт* люк*", "ашық люк*", "open manhole");

    static {
        CATEGORY_KEYWORDS.put("EDUCATION_SERVICES", List.of(
                "зачислен*", "первый класс", "садик*", "детсад*", "учител*", "воспитател*", "школа отказ*", "не берут ребенка", "мұғалім*", "teacher*", "school refuses", "school principal", "школьн* питан*", "детск* сад*", "мектепке", "мектепте", "сабақ*", "балабақша*", "school enrol*", "school meal*", "kindergarten*"));
        CATEGORY_KEYWORDS.put("ROAD_SURFACE", List.of(
                "яма", "ямы", "яму", "ямой", "ямами", "выбоин*", "ямк*", "провал*", "бордюр*", "поребрик*", "дорожек", "ухаб*", "разбит* дорог*", "асфальтирован*", "брусчатк*", "плитк* на тротуар*", "колея", "колеи", "дорога", "дороге", "дороги", "дорогу", "дорожн*", "асфальт*", "трещин*", "проезж* част*", "тротуар*",
                "шұңқыр*", "ойық*", "ойылып", "жолақ*", "көпір*", "hole", "holes", "pavement", "sidewalk*", "curb*", "жол", "жолда*", "жолды*", "жолы", "жол жабын*", "pothole*", "road", "roads", "asphalt", "crack*", "carriageway"));
        CATEGORY_KEYWORDS.put("STREET_LIGHTING", List.of(
                "фонар*", "освещ*", "светильник*", "лампоч*", "без света", "прожектор*", "не светит*", "ничего не видно", "қараңғы*", "шырақ*", "бағаналар* жан*", "освещен*", "лампа", "лампы", "лампу", "не горит", "не горят", "темно", "нет света", "шам", "шамы", "шамдар*", "жарық", "жарығы", "жарықтандыр*",
                "streetlight*", "lights", "dark", "bulb*", "lantern*", "street light*", "lamp*", "lighting"));
        CATEGORY_KEYWORDS.put("WASTE_COLLECTION", List.of(
                "мусор*", "урна", "урны", "урну", "хлам*", "отброс*", "вывоз*", "вывезти", "әкетпе*", "жәшік*", "күл", "отход*", "контейнер*", "свалк*", "помойк*", "бак", "баки", "баков", "гору пакетов", "қоқыс*", "қалдық*",
                "garbage", "rubbish", "litter*", "dumpster*", "dump", "trash", "waste", "bin", "bins", "refuse"));
        CATEGORY_KEYWORDS.put("WATER_SUPPLY", List.of(
                "вода", "воды", "воду", "воде", "водой", "водопровод*", "водоканал*", "трубопровод*", "прорвало", "фонтан*", "отключ* вод*", "горяч* вод*", "холодн* вод*", "гидрант*", "водоснабж*", "кран", "крана", "труба", "трубу", "трубы", "напор*", "канализац*",
                "су", "суы", "судың", "ауыз су", "суық су", "ыстық су", "су келме*", "су жоқ", "water main", "plumbing", "sewage", "sewer*", "құбыр*", "water", "pipe*", "tap", "leak*"));
    }

    public ComplaintCategorySuggestion classify(String title, String description) {
        List<String> words = words((title == null ? "" : title) + " " + (description == null ? "" : description));

        String bestCategory = "OTHER";
        List<String> bestMatches = List.of();
        for (Map.Entry<String, List<String>> entry : CATEGORY_KEYWORDS.entrySet()) {
            List<String> matched = entry.getValue().stream().filter(k -> matches(words, k)).toList();
            if (matched.size() > bestMatches.size()) {
                bestCategory = entry.getKey();
                bestMatches = matched;
            }
        }

        Urgency urgency = CRITICAL_KEYWORDS.stream().anyMatch(k -> matches(words, k)) ? Urgency.CRITICAL
                : HIGH_KEYWORDS.stream().anyMatch(k -> matches(words, k)) ? Urgency.HIGH : Urgency.MEDIUM;
        double confidence = bestMatches.isEmpty() ? 0.2 : Math.min(0.5 + 0.15 * bestMatches.size(), 0.95);
        List<String> shown = bestMatches.stream().map(k -> k.replace("*", "")).toList();
        String rationale = shown.isEmpty()
                ? "No known keywords matched; routed to a general category for manual triage."
                : "Matched keyword(s): " + String.join(", ", shown) + ".";
        return new ComplaintCategorySuggestion(bestCategory, urgency, confidence, shown, "RULE_BASED", rationale);
    }

    private static List<String> words(String text) {
        return java.util.Arrays.stream(text.toLowerCase(Locale.forLanguageTag("ru")).split("[^\\p{L}\\p{N}]+"))
                .filter(v -> !v.isEmpty()).toList();
    }

    private static boolean matches(List<String> words, String keyword) {
        String[] parts = keyword.split(" ");
        for (int start = 0; start + parts.length <= words.size(); start++) {
            boolean all = true;
            for (int i = 0; i < parts.length && all; i++) {
                String word = words.get(start + i);
                all = parts[i].endsWith("*") ? word.startsWith(parts[i].substring(0, parts[i].length() - 1)) : word.equals(parts[i]);
            }
            if (all) return true;
        }
        return false;
    }
}
