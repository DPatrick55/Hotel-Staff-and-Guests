package hotelstaffandguests.ai;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/ai")
public class AiInteractionController {

    private final AiInteractionService aiInteractionService;

    private final AiSuggestionConfirmationService
            aiSuggestionConfirmationService;

    public AiInteractionController(
            AiInteractionService aiInteractionService,
            AiSuggestionConfirmationService
                    aiSuggestionConfirmationService) {

        this.aiInteractionService = aiInteractionService;

        this.aiSuggestionConfirmationService =
                aiSuggestionConfirmationService;
    }

    // Generarea unei sugestii Gemini.
    @PostMapping("/suggestions")
    @PreAuthorize("hasAnyRole('ADMIN', 'RECEPTIONIST')")
    public ResponseEntity<AiSuggestionResponse> generate(
            @RequestBody AiSuggestionRequest request,
            Authentication authentication) {

        AiSuggestionResponse response =
                aiInteractionService.generate(
                        request,
                        authentication.getName()
                );

        return ResponseEntity.ok(response);
    }

    // Confirmarea sugestiei si crearea sarcinii.
    @PostMapping("/suggestions/{id}/confirm")
    @PreAuthorize("hasAnyRole('ADMIN', 'RECEPTIONIST')")
    public ResponseEntity<Map<String, Object>> confirm(
            @PathVariable Long id,
            @RequestBody AiSuggestionConfirmRequest request,
            Authentication authentication) {

        Long taskId =
                aiSuggestionConfirmationService.confirm(
                        id,
                        request,
                        authentication.getName()
                );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(Map.of(
                        "interactionId", id,
                        "taskId", taskId,
                        "status", "USED"
                ));
    }
}