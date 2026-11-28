
package hotelstaffandguests.ai;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@SpringBootTest(properties = "bootstrap.enabled=false")
class AiInteractionServiceTest {

    @Autowired
    private AiInteractionService service;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoBean
    private GeminiClient geminiClient;

    private String inputText;

    private static final String VALID_JSON = """
            {
                "title": "Verificare aer conditionat",
                "description": "Verificarea sistemului de climatizare.",
                "type": "MAINTENANCE",
                "department": "MAINTENANCE",
                "priority": "NORMAL"
            }
            """;

    @BeforeEach
    void setUp() {
        inputText = "TEST-AI-" + UUID.randomUUID();

        when(geminiClient.getModel())
                .thenReturn("gemini-test");
    }

    @AfterEach
    void cleanUp() {
        jdbcTemplate.update(
                "DELETE FROM ai_interactions WHERE input_text = ?",
                inputText
        );
    }

    @Test
    void shouldGenerateValidSuggestion() {
        when(geminiClient.generateJson(anyString()))
                .thenReturn(VALID_JSON);

        AiSuggestionResponse result = service.generate(
                new AiSuggestionRequest(1L, inputText),
                "admin"
        );

        assertNotNull(result.id());
        assertEquals(AiInteraction.Status.READY, result.status());
        assertEquals("gemini-test", result.model());
        assertEquals(1L, result.roomId());
        assertEquals(inputText, result.inputText());
        assertNotNull(result.suggestionJson());

        assertEquals("READY", getDatabaseStatus(result.id()));

        verify(geminiClient, times(1))
                .generateJson(anyString());
    }

    @Test
    void shouldMarkInteractionAsFailedWhenGeminiFails() {
        when(geminiClient.generateJson(anyString()))
                .thenThrow(new IllegalStateException(
                        "Eroare Gemini simulata"
                ));

        AiSuggestionResponse result = service.generate(
                new AiSuggestionRequest(1L, inputText),
                "admin"
        );

        assertNotNull(result.id());
        assertEquals(AiInteraction.Status.FAILED, result.status());
        assertNull(result.suggestionJson());

        assertEquals("FAILED", getDatabaseStatus(result.id()));

        verify(geminiClient, times(1))
                .generateJson(anyString());
    }

    @Test
    void shouldRejectInvalidGeminiJson() {
        when(geminiClient.generateJson(anyString()))
                .thenReturn("{invalid json");

        AiSuggestionResponse result = service.generate(
                new AiSuggestionRequest(1L, inputText),
                "admin"
        );

        assertNotNull(result.id());
        assertEquals(AiInteraction.Status.FAILED, result.status());
        assertNull(result.suggestionJson());

        assertEquals("FAILED", getDatabaseStatus(result.id()));

        verify(geminiClient, times(1))
                .generateJson(anyString());
    }

    @Test
    void shouldRejectEmptyInputWithoutCallingGemini() {
        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> service.generate(
                        new AiSuggestionRequest(1L, ""),
                        "admin"
                )
        );

        assertTrue(exception.getMessage().contains(
                "Descrierea problemei este obligatorie"
        ));

        verify(geminiClient, never())
                .generateJson(anyString());
    }

    private String getDatabaseStatus(Long id) {
        return jdbcTemplate.queryForObject(
                "SELECT status FROM ai_interactions WHERE id = ?",
                String.class,
                id
        );
    }
}
