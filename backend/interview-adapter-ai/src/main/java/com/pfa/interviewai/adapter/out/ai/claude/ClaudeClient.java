package com.pfa.interviewai.adapter.out.ai.claude;

import com.pfa.interviewai.adapter.out.ai.metrics.AiMetrics;
import com.pfa.interviewai.adapter.out.ai.parsing.Json;
import com.pfa.interviewai.domain.exception.AiUnavailableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.JsonNode;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Appel HTTP à l'API Messages d'Anthropic, comme callClaude() du legacy. */
public class ClaudeClient {

    private static final Logger log = LoggerFactory.getLogger(ClaudeClient.class);
    static final String PROVIDER = "claude";

    private final ClaudeSettings settings;
    private final HttpClient http;
    private final AiMetrics metrics;

    public ClaudeClient(ClaudeSettings settings, HttpClient http, AiMetrics metrics) {
        this.settings = settings;
        this.http = http;
        this.metrics = metrics;
    }

    /**
     * @return le texte du premier bloc de contenu
     * @throws AiUnavailableException « Claude API call failed: … » pour toute erreur (clé absente, réseau, HTTP ≠ 200)
     */
    public String call(String systemPrompt, String userPrompt, String operation) {
        log.info("Claude API call — operation={}, promptLength={}", operation, userPrompt.length());
        return metrics.record(PROVIDER, operation, userPrompt.length(), () -> {
            try {
                return send(systemPrompt, userPrompt, operation);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw failure(e);
            } catch (Exception e) {
                throw failure(e);
            }
        });
    }

    private String send(String systemPrompt, String userPrompt, String operation)
            throws IOException, InterruptedException {
        long start = System.nanoTime();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", settings.model());
        body.put("max_tokens", settings.maxTokens());
        if (systemPrompt != null && !systemPrompt.isBlank()) {
            body.put("system", systemPrompt);
        }
        body.put("messages", List.of(Map.of("role", "user", "content", userPrompt)));

        HttpRequest request = HttpRequest.newBuilder(URI.create(settings.url()))
                .header("x-api-key", apiKey())
                .header("anthropic-version", settings.version())
                .header("Content-Type", "application/json")
                .timeout(settings.timeout())
                .POST(HttpRequest.BodyPublishers.ofString(Json.MAPPER.writeValueAsString(body)))
                .build();
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
        log.info("Claude API response — operation={}, status={}, elapsed={}ms", operation, response.statusCode(),
                (System.nanoTime() - start) / 1_000_000);

        if (response.statusCode() != 200) {
            throw new IllegalStateException("Anthropic API returned " + response.statusCode() + ": " + response.body());
        }
        JsonNode content = Json.parse(response.body()).get("content");
        if (content == null || !content.isArray() || content.isEmpty()) {
            throw new IllegalStateException("Unexpected API response: " + response.body());
        }
        return Json.text(content.get(0).get("text"));
    }

    private String apiKey() {
        String key = settings.apiKey().get();
        if (key == null || key.isBlank()) {
            throw new IllegalStateException("ANTHROPIC_API_KEY environment variable is not set. "
                    + "Set it before starting the application.");
        }
        return key.strip();
    }

    private static AiUnavailableException failure(Exception e) {
        log.error("Claude API error: {}", e.getMessage());
        return new AiUnavailableException("Claude API call failed: " + e.getMessage(), e);
    }
}
