package hotelstaffandguests.ai;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.ResourceAccessException;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Map;

@Component
public class GeminiClient {

    private final RestClient restClient;
    private final String apiKey;
    private final String model;

    private static final int MAX_ATTEMPTS = 3;

    public GeminiClient(
            @Value("${gemini.api-key:}") String apiKey,
            @Value("${gemini.model}") String model,
            @Value("${gemini.base-url}") String baseUrl) {

        this.apiKey = apiKey.strip();
        this.model = model.strip();

        // Timeout pentru stabilirea conexiunii.
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();

        JdkClientHttpRequestFactory requestFactory =
                new JdkClientHttpRequestFactory(httpClient);

        // Timeout pentru raspunsul Gemini.
        requestFactory.setReadTimeout(Duration.ofSeconds(120));

        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .build();
    }

    public String getModel() {
        return model;
    }

    public String generateJson(String prompt) {

        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException(
                    "Cheia API Gemini nu este configurata."
            );
        }

        if (prompt == null || prompt.isBlank()) {
            throw new IllegalArgumentException(
                    "Textul solicitarii AI este obligatoriu."
            );
        }

        // Construim solicitarea JSON.
        Map<String, Object> requestBody = Map.of(
                "contents", List.of(
                        Map.of(
                                "parts", List.of(
                                        Map.of("text", prompt)
                                )
                        )
                ),
                "generationConfig", Map.of(
                        "responseMimeType", "application/json"
                )
        );

        // Reincercari limitate pentru eroarea 503.
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {

            try {

                Map<?, ?> response = restClient.post()
                        .uri(
                                "/v1beta/models/{model}:generateContent",
                                model
                        )
                        .header("x-goog-api-key", apiKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(requestBody)
                        .retrieve()
                        .body(Map.class);

                return extractResponseText(response);

            } catch (RestClientResponseException exception) {

                int status = exception.getStatusCode().value();

                if (status == 503 && attempt < MAX_ATTEMPTS) {

                    waitBeforeRetry(attempt);
                    continue;
                }

                throw new IllegalStateException(
                        switch (status) {
                            case 400 -> "Solicitare Gemini invalida.";
                            case 401, 403 -> "Accesul la Gemini a fost refuzat.";
                            case 404 -> "Modelul Gemini nu este disponibil.";
                            case 429 -> "Limita de utilizare Gemini a fost atinsa.";
                            case 503 -> "Serviciul Gemini este temporar indisponibil.";
                            default -> "Eroare Gemini API: HTTP " + status;
                        }
                );

            } catch (ResourceAccessException exception) {

                throw new IllegalStateException(
                        "Conexiunea Gemini a esuat sau timpul de asteptare a expirat."
                );

            } catch (RestClientException exception) {

                throw new IllegalStateException(
                        "Comunicarea cu Gemini API a esuat."
                );
            }
        }

        throw new IllegalStateException(
                "Solicitarea Gemini nu a putut fi finalizata."
        );
    }

    private String extractResponseText(Map<?, ?> response) {

        if (response == null
                || !(response.get("candidates") instanceof List<?> candidates)
                || candidates.isEmpty()) {

            throw new IllegalStateException(
                    "Gemini nu a returnat nicio sugestie."
            );
        }

        if (!(candidates.get(0) instanceof Map<?, ?> candidate)
                || !"STOP".equals(candidate.get("finishReason"))
                || !(candidate.get("content") instanceof Map<?, ?> content)
                || !(content.get("parts") instanceof List<?> parts)) {

            throw new IllegalStateException(
                    "Raspunsul Gemini este incomplet sau invalid."
            );
        }

        StringBuilder result = new StringBuilder();

        for (Object item : parts) {

            if (item instanceof Map<?, ?> part
                    && !Boolean.TRUE.equals(part.get("thought"))
                    && part.get("text") instanceof String text) {

                result.append(text);
            }
        }

        if (result.toString().isBlank()) {
            throw new IllegalStateException(
                    "Gemini a returnat un raspuns gol."
            );
        }

        return result.toString();
    }

    private void waitBeforeRetry(int attempt) {

        try {

            Thread.sleep(2000L * attempt);

        } catch (InterruptedException exception) {

            Thread.currentThread().interrupt();

            throw new IllegalStateException(
                    "Solicitarea Gemini a fost intrerupta."
            );
        }
    }
}