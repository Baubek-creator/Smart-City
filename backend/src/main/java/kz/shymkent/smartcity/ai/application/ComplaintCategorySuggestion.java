package kz.shymkent.smartcity.ai.application;

import kz.shymkent.smartcity.ai.domain.Urgency;

import java.util.List;

/**
 * Output of {@link CategorizeComplaintUseCase} (mini-project #7). {@code categoryCode}
 * always resolves to a real {@code org.categories.code} (falls back to {@code "OTHER"}
 * when nothing matches, never null) so the caller in {@code complaint.application} can
 * always look it up without a null-check branch.
 */
public record ComplaintCategorySuggestion(
        String categoryCode,
        Urgency urgency,
        double confidence,
        List<String> matchedKeywords,
        String method,      // "LLM" or "RULE_BASED"
        String rationale     // short, human-readable explanation shown to staff for trust/transparency
) {
}
