package hotelstaffandguests.ai;

public record AiSuggestionRequest(
        Long roomId,
        String inputText
) {
}