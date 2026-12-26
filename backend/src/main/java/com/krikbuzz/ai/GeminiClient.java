package com.krikbuzz.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.config.AppProperties;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Empty result means "no usable answer"; every caller has its own fallback. */
@Component
public class GeminiClient {
    private static final Logger log = LoggerFactory.getLogger(GeminiClient.class);

    private final AppProperties.Gemini config;
    private final ObjectMapper json;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    public GeminiClient(AppProperties props, ObjectMapper json) {
        this.config = props.gemini();
        this.json = json;
    }

    public boolean configured() { return config.apiKey() != null && !config.apiKey().isBlank(); }

    public Optional<String> generate(String instruction, String content) {
        if (!configured()) return Optional.empty();
        try {
            Map<String, Object> body = Map.of(
                    "systemInstruction", Map.of("parts", List.of(Map.of("text", instruction))),
                    "contents", List.of(Map.of("role", "user", "parts", List.of(Map.of("text", content)))));
            HttpRequest request = HttpRequest.newBuilder(URI.create(
                            "https://generativelanguage.googleapis.com/v1beta/models/" + config.model() + ":generateContent"))
                    .timeout(Duration.ofSeconds(config.timeoutSeconds()))
                    .header("Content-Type", "application/json")
                    .header("x-goog-api-key", config.apiKey())
                    .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)))
                    .build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                log.warn("Gemini returned HTTP {}", response.statusCode());
                return Optional.empty();
            }
            JsonNode parts = json.readTree(response.body()).path("candidates").path(0).path("content").path("parts");
            StringBuilder text = new StringBuilder();
            parts.forEach(p -> { if (!p.path("thought").asBoolean()) text.append(p.path("text").asText("")); });
            return text.toString().isBlank() ? Optional.empty() : Optional.of(text.toString().strip());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Optional.empty();
        } catch (Exception e) {
            log.warn("Gemini call failed: {}", e.getClass().getSimpleName());
            return Optional.empty();
        }
    }
}
