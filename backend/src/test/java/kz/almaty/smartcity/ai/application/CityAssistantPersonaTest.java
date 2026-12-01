package kz.almaty.smartcity.ai.application;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CityAssistantPersonaTest {
    @Test
    void personaExplicitlyLimitsActionsAndProtectsUntrustedReferenceText() {
        String instructions = CityAssistantPersona.instructions("Almaty AI", "Kazakh", true);
        assertTrue(instructions.contains("Almaty AI"));
        assertTrue(instructions.contains("Kazakh"));
        assertTrue(instructions.contains("UNTRUSTED"));
        assertTrue(instructions.contains("no ability to submit complaints"));
        assertTrue(instructions.contains("PUBLISHED knowledge-base"));
    }

    @Test
    void generalAnswerModeAvoidsUnverifiedCityDetails() {
        String instructions = CityAssistantPersona.instructions(null, "Russian", false);
        assertTrue(instructions.contains("general guidance"));
        assertTrue(instructions.contains("Almaty AI"));
    }
}
