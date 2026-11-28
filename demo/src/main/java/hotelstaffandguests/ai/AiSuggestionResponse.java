package hotelstaffandguests.ai;

import java.time.Instant;

public record AiSuggestionResponse(
        Long id,
        Long requestedBy,
        Long roomId,
        String inputText,
        String suggestionJson,
        String model,
        AiInteraction.Status status,
        Instant createdAt
) {

    public static AiSuggestionResponse from(AiInteraction interaction) {

        return new AiSuggestionResponse(
                interaction.getId(),
                interaction.getRequestedBy().getId(),
                interaction.getRoom().getId(),
                interaction.getInputText(),
                interaction.getSuggestionJson(),
                interaction.getModel(),
                interaction.getStatus(),
                interaction.getCreatedAt()
        );
    }
}