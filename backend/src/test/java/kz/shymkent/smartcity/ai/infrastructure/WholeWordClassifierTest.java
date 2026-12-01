package kz.shymkent.smartcity.ai.infrastructure;

import kz.shymkent.smartcity.ai.domain.Urgency;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WholeWordClassifierTest {

    private final RuleBasedComplaintClassifier classifier = new RuleBasedComplaintClassifier();

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "Во дворе бегает стая бездомных собак|OTHER", "Неверная сумма в квитанции|OTHER",
            "Прямая остановка автобуса отменена|OTHER", "Очень дорого стоит проезд|OTHER",
            "Мусор не убирают|WASTE_COLLECTION", "Біздің көшеде көше жарығы жоқ|STREET_LIGHTING",
            "Из крана идёт ржавая вода|WATER_SUPPLY", "Не работает уличный фонарь|STREET_LIGHTING",
            "Огромная яма на дороге|ROAD_SURFACE", "Мектепте төрт күн сабақ жоқ|EDUCATION_SERVICES"})
    void doesNotMatchInsideOtherWords(String text, String category) {
        assertEquals(category, classifier.classify(text, "").categoryCode(), text);
    }

    @Test
    void fourIsNotFire() {
        assertEquals(Urgency.MEDIUM, classifier.classify("Мектепте төрт күн сабақ жоқ", "").urgency());
        assertEquals(Urgency.CRITICAL, classifier.classify("Үйде өрт шықты", "").urgency());
    }
}
