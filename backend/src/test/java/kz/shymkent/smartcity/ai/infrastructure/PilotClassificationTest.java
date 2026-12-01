package kz.shymkent.smartcity.ai.infrastructure;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class PilotClassificationTest {
    @Test
    void evaluateOfflineClassifierOnSyntheticMultilingualExamples() throws Exception {
        var classifier = new RuleBasedComplaintClassifier();
        var correct = new TreeMap<String,Integer>();
        int total = 0;
        try (var reader = new BufferedReader(new InputStreamReader(
                getClass().getResourceAsStream("/pilot-classification.tsv"), StandardCharsets.UTF_8))) {
            for (String line : reader.lines().toList()) {
                var pair = line.split("\\t", 2);
                var result = classifier.classify(pair[1], "");
                correct.merge(pair[0], result.categoryCode().equals(pair[0]) ? 1 : 0, Integer::sum);
                total++;
            }
        }
        assertEquals(50, total);
        System.out.println("Offline classifier: correct out of 10 per category " + correct);
    }
}
