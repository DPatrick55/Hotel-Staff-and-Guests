
package hotelstaffandguests.ai;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AiSuggestionValidatorTest {

    private final AiSuggestionValidator validator =
            new AiSuggestionValidator();

    private static final String VALID_JSON = """
            {
                "title": "Verificare aer conditionat",
                "description": "Verificarea sistemului de climatizare.",
                "type": "MAINTENANCE",
                "department": "MAINTENANCE",
                "priority": "NORMAL"
            }
            """;

    @Test
    void shouldAcceptValidMaintenanceSuggestion() {
        AiTaskSuggestion result = validator.validate(VALID_JSON);

        assertEquals("Verificare aer conditionat", result.title());
        assertEquals("Verificarea sistemului de climatizare.",
                result.description());
        assertEquals("MAINTENANCE", result.type().name());
        assertEquals("MAINTENANCE", result.department().name());
        assertEquals("NORMAL", result.priority().name());
    }

    @Test
    void shouldAcceptValidCleaningSuggestion() {
        String json = VALID_JSON
                .replace("\"type\": \"MAINTENANCE\"",
                        "\"type\": \"CLEANING\"")
                .replace("\"department\": \"MAINTENANCE\"",
                        "\"department\": \"HOUSEKEEPING\"");

        AiTaskSuggestion result = validator.validate(json);

        assertEquals("CLEANING", result.type().name());
        assertEquals("HOUSEKEEPING", result.department().name());
    }

    @Test
    void shouldAcceptValidGuestServiceSuggestion() {
        String json = VALID_JSON
                .replace("\"type\": \"MAINTENANCE\"",
                        "\"type\": \"GUEST_SERVICE\"")
                .replace("\"department\": \"MAINTENANCE\"",
                        "\"department\": \"GUEST_SERVICES\"");

        AiTaskSuggestion result = validator.validate(json);

        assertEquals("GUEST_SERVICE", result.type().name());
        assertEquals("GUEST_SERVICES", result.department().name());
    }

    @Test
    void shouldRejectMalformedJson() {
        assertThrows(IllegalArgumentException.class,
                () -> validator.validate("{invalid json"));
    }

    @Test
    void shouldRejectMissingField() {
        String json = """
                {
                    "title": "Verificare camera",
                    "description": "Verificare tehnica.",
                    "type": "MAINTENANCE",
                    "department": "MAINTENANCE"
                }
                """;

        assertThrows(IllegalArgumentException.class,
                () -> validator.validate(json));
    }

    @Test
    void shouldRejectUnexpectedField() {
        String json = VALID_JSON.replace(
                "\"priority\": \"NORMAL\"",
                "\"priority\": \"NORMAL\", \"extra\": \"invalid\""
        );

        assertThrows(IllegalArgumentException.class,
                () -> validator.validate(json));
    }

    @Test
    void shouldRejectEmptyTitle() {
        String json = VALID_JSON.replace(
                "Verificare aer conditionat", "   "
        );

        assertThrows(IllegalArgumentException.class,
                () -> validator.validate(json));
    }

    @Test
    void shouldRejectInvalidTaskType() {
        String json = VALID_JSON.replace(
                "\"type\": \"MAINTENANCE\"",
                "\"type\": \"UNKNOWN\""
        );

        assertThrows(IllegalArgumentException.class,
                () -> validator.validate(json));
    }

    @Test
    void shouldRejectInvalidPriority() {
        String json = VALID_JSON.replace(
                "\"priority\": \"NORMAL\"",
                "\"priority\": \"URGENT\""
        );

        assertThrows(IllegalArgumentException.class,
                () -> validator.validate(json));
    }

    @Test
    void shouldRejectMismatchedDepartment() {
        String json = VALID_JSON.replace(
                "\"department\": \"MAINTENANCE\"",
                "\"department\": \"HOUSEKEEPING\""
        );

        assertThrows(IllegalArgumentException.class,
                () -> validator.validate(json));
    }

    @Test
    void shouldRejectTitleLongerThan150Characters() {
        String json = VALID_JSON.replace(
                "Verificare aer conditionat", "A".repeat(151)
        );

        assertThrows(IllegalArgumentException.class,
                () -> validator.validate(json));
    }

    @Test
    void shouldRejectDescriptionLongerThan4000Characters() {
        String json = VALID_JSON.replace(
                "Verificarea sistemului de climatizare.",
                "A".repeat(4001)
        );

        assertThrows(IllegalArgumentException.class,
                () -> validator.validate(json));
    }

    @Test
    void shouldRejectDuplicateJsonFields() {
        String json = VALID_JSON.replace(
                "\"priority\": \"NORMAL\"",
                "\"priority\": \"NORMAL\", \"priority\": \"HIGH\""
        );

        assertThrows(IllegalArgumentException.class,
                () -> validator.validate(json));
    }

    @Test
    void shouldRejectTrailingJsonContent() {
        String json = VALID_JSON + "{}";

        assertThrows(IllegalArgumentException.class,
                () -> validator.validate(json));
    }
}
