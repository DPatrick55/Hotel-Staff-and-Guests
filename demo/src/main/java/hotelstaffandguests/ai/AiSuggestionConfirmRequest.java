package hotelstaffandguests.ai;

import java.time.Instant;

public record AiSuggestionConfirmRequest(
        Instant dueAt
) {
}