package com.pfa.interviewai.adapter.out.ai.ollama;

import com.pfa.interviewai.adapter.out.ai.metrics.AiMetrics;
import com.pfa.interviewai.adapter.out.ai.parsing.Json;
import com.pfa.interviewai.adapter.out.ai.parsing.JsonExtraction;
import com.pfa.interviewai.domain.exception.AiUnavailableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.ConnectException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Appel à /api/chat d'Ollama, avec les messages d'erreur du legacy (callOllama). */
public class OllamaClient {

    private static final Logger log = LoggerFactory.getLogger(OllamaClient.class);
    static final String PROVIDER = "ollama";
    static final String UNREACHABLE = "Ollama server is unreachable. Make sure Ollama is running: ollama serve";
    static final int NUM_PREDICT = 1500;

    private final OllamaSettings settings;
    private final HttpClient http;
    private final AiMetrics metrics;

    public OllamaClient(OllamaSettings settings, AiMetrics metrics) {
        this(settings, HttpClient.newBuilder().connectTimeout(settings.connectTimeout()).build(), metrics);
    }

    OllamaClient(OllamaSettings settings, HttpClient http, AiMetrics metrics) {
        this.settings = settings;
        this.http = http;
        this.metrics = metrics;
    }

    /** @return le premier objet JSON extrait du contenu de la réponse */
    public String call(String systemPrompt, String userPrompt, double temperature, String operation) {
        log.info("Ollama API call — model={}, operation={}, promptLength={}", settings.model(), operation,
                userPrompt.length());
        return metrics.record(PROVIDER, operation, userPrompt.length(),
                () -> send(systemPrompt, userPrompt, temperature, operation));
    }

    private String send(String systemPrompt, String userPrompt, double temperature, String operation) {
        long start = System.nanoTime();
        Map<String, Object> options = new LinkedHashMap<>();
        options.put("temperature", temperature);
        options.put("num_predict", NUM_PREDICT);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", settings.model());
        body.put("stream", false);
        body.put("format", "json");
        body.put("messages", List.of(
                Map.of("role", "system", "content", systemPrompt),
                Map.of("role", "user", "content", userPrompt)));
        body.put("options", options);

        String rawContent = null;
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(settings.url() + "/api/chat"))
                    .header("Content-Type", "application/json")
                    .timeout(settings.readTimeout())
                    .POST(HttpRequest.BodyPublishers.ofString(Json.MAPPER.writeValueAsString(body)))
                    .build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            log.info("Ollama API response — operation={}, status={}, elapsed={}ms", operation,
                    response.statusCode(), (System.nanoTime() - start) / 1_000_000);
            if (response.statusCode() != 200) {
                throw new AiUnavailableException("Ollama returned HTTP " + response.statusCode() + ": "
                        + response.body());
            }
            rawContent = Json.text(Json.parse(response.body()).get("message").get("content"));
            log.debug("Ollama raw content: {}", rawContent.length() > 500
                    ? rawContent.substring(0, 500) + "..." : rawContent);
            return JsonExtraction.extractJson(JsonExtraction.sanitize(rawContent));
        } catch (ConnectException | HttpConnectTimeoutException e) {
            throw new AiUnavailableException(UNREACHABLE, e);
        } catch (HttpTimeoutException e) {
            throw new AiUnavailableException("Ollama request timed out after " + settings.readTimeout().toMillis()
                    + "ms. Mistral 7B on CPU may be too slow for this prompt — try a shorter input or larger timeout.",
                    e);
        } catch (AiUnavailableException e) {
            throw e;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AiUnavailableException(UNREACHABLE, e);
        } catch (Exception e) {
            if (rawContent != null) {
                throw new AiUnavailableException("Ollama response parsing failed. Raw: " + rawContent, e);
            }
            throw new AiUnavailableException(UNREACHABLE, e);
        }
    }
}
