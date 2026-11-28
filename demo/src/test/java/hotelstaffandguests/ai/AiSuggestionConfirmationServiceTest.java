
package hotelstaffandguests.ai;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@SpringBootTest(properties = "bootstrap.enabled=false")
class AiSuggestionConfirmationServiceTest {

    @Autowired
    private AiInteractionService interactionService;

    @Autowired
    private AiSuggestionConfirmationService confirmationService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoBean
    private GeminiClient geminiClient;

    private String inputText;

    private static final String VALID_JSON = """
            {
                "title": "Verificare televizor",
                "description": "Verificarea televizorului din camera.",
                "type": "MAINTENANCE",
                "department": "MAINTENANCE",
                "priority": "NORMAL"
            }
            """;

    @BeforeEach
    void setUp() {
        inputText = "TEST-AI-CONFIRM-" + UUID.randomUUID();

        when(geminiClient.getModel())
                .thenReturn("gemini-test");

        when(geminiClient.generateJson(anyString()))
                .thenReturn(VALID_JSON);
    }

    @AfterEach
    void cleanUp() {
        jdbcTemplate.update("""
                DELETE FROM tasks
                WHERE ai_interaction_id IN (
                    SELECT id FROM ai_interactions
                    WHERE input_text = ?
                )
                """, inputText);

        jdbcTemplate.update(
                "DELETE FROM ai_interactions WHERE input_text = ?",
                inputText
        );
    }

    @Test
    void shouldCreateTaskAndMarkSuggestionAsUsed() {
        Long interactionId = generateSuggestion();

        Long taskId = confirmationService.confirm(
                interactionId,
                validConfirmation(),
                "admin"
        );

        assertNotNull(taskId);
        assertEquals("USED", getInteractionStatus(interactionId));
        assertEquals(1, countTasks(interactionId));

        assertEquals("Verificare televizor",
                jdbcTemplate.queryForObject(
                        "SELECT title FROM tasks WHERE id = ?",
                        String.class,
                        taskId
                ));

        assertEquals("OPEN",
                jdbcTemplate.queryForObject(
                        "SELECT status FROM tasks WHERE id = ?",
                        String.class,
                        taskId
                ));

        assertEquals("MAINTENANCE",
                jdbcTemplate.queryForObject(
                        "SELECT type FROM tasks WHERE id = ?",
                        String.class,
                        taskId
                ));

        assertEquals("MAINTENANCE",
                jdbcTemplate.queryForObject(
                        "SELECT department FROM tasks WHERE id = ?",
                        String.class,
                        taskId
                ));

        assertEquals("NORMAL",
                jdbcTemplate.queryForObject(
                        "SELECT priority FROM tasks WHERE id = ?",
                        String.class,
                        taskId
                ));
    }

    @Test
    void shouldRejectDuplicateConfirmation() {
        Long interactionId = generateSuggestion();

        confirmationService.confirm(
                interactionId,
                validConfirmation(),
                "admin"
        );

        assertThrows(RuntimeException.class,
                () -> confirmationService.confirm(
                        interactionId,
                        validConfirmation(),
                        "admin"
                ));

        assertEquals("USED", getInteractionStatus(interactionId));
        assertEquals(1, countTasks(interactionId));
    }

    @Test
    void shouldRejectFailedSuggestion() {
        when(geminiClient.generateJson(anyString()))
                .thenThrow(new IllegalStateException(
                        "Eroare Gemini simulata"
                ));

        AiSuggestionResponse result = interactionService.generate(
                new AiSuggestionRequest(1L, inputText),
                "admin"
        );

        assertEquals(AiInteraction.Status.FAILED, result.status());

        assertThrows(RuntimeException.class,
                () -> confirmationService.confirm(
                        result.id(),
                        validConfirmation(),
                        "admin"
                ));

        assertEquals("FAILED", getInteractionStatus(result.id()));
        assertEquals(0, countTasks(result.id()));
    }

    @Test
    void shouldRejectPastDeadline() {
        Long interactionId = generateSuggestion();

        AiSuggestionConfirmRequest request =
                new AiSuggestionConfirmRequest(
                        Instant.now().minusSeconds(3600)
                );

        assertThrows(RuntimeException.class,
                () -> confirmationService.confirm(
                        interactionId,
                        request,
                        "admin"
                ));

        assertEquals("READY", getInteractionStatus(interactionId));
        assertEquals(0, countTasks(interactionId));
    }

    @Test
    void shouldAllowReceptionistToConfirmSuggestion() {
        AiSuggestionResponse result = interactionService.generate(
                new AiSuggestionRequest(1L, inputText),
                "mihai.receptie"
        );

        assertEquals(AiInteraction.Status.READY, result.status());

        Long taskId = confirmationService.confirm(
                result.id(),
                validConfirmation(),
                "mihai.receptie"
        );

        assertNotNull(taskId);
        assertEquals("USED", getInteractionStatus(result.id()));
        assertEquals(1, countTasks(result.id()));
    }

    @Test
    void shouldRejectStaffConfirmation() {
        Long interactionId = generateSuggestion();

        assertThrows(RuntimeException.class,
                () -> confirmationService.confirm(
                        interactionId,
                        validConfirmation(),
                        "ana.staff"
                ));

        assertEquals("READY", getInteractionStatus(interactionId));
        assertEquals(0, countTasks(interactionId));
    }

    private Long generateSuggestion() {
        AiSuggestionResponse result = interactionService.generate(
                new AiSuggestionRequest(1L, inputText),
                "admin"
        );

        assertEquals(AiInteraction.Status.READY, result.status());

        return result.id();
    }

    private AiSuggestionConfirmRequest validConfirmation() {
        return new AiSuggestionConfirmRequest(
                Instant.now().plusSeconds(86400)
        );
    }

    private String getInteractionStatus(Long id) {
        return jdbcTemplate.queryForObject(
                "SELECT status FROM ai_interactions WHERE id = ?",
                String.class,
                id
        );
    }

    private int countTasks(Long interactionId) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM tasks WHERE ai_interaction_id = ?",
                Integer.class,
                interactionId
        );

        return count == null ? 0 : count;
    }
}
