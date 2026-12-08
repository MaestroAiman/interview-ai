package com.pfa.interviewai.adapter.out.ai;

import com.pfa.interviewai.adapter.out.ai.fallback.Fallbacks;
import com.pfa.interviewai.adapter.out.ai.metrics.AiMetrics;
import com.pfa.interviewai.adapter.out.ai.ollama.OllamaAiProvider;
import com.pfa.interviewai.adapter.out.ai.ollama.OllamaClient;
import com.pfa.interviewai.adapter.out.ai.ollama.OllamaSettings;
import com.pfa.interviewai.adapter.out.ai.parsing.Json;
import com.pfa.interviewai.domain.exception.AiUnavailableException;
import com.pfa.interviewai.domain.model.ai.AdaptiveLevel;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import java.io.IOException;
import java.net.ServerSocket;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OllamaAiProviderTest {

    private FakeHttpServer server;
    private OllamaAiProvider provider;

    @BeforeEach
    void setUp() throws IOException {
        server = new FakeHttpServer();
        provider = provider(server.url());
    }

    @AfterEach
    void tearDown() {
        server.close();
    }

    private static OllamaAiProvider provider(String url) {
        var settings = new OllamaSettings(url, "mistral:7b", Duration.ofSeconds(2), Duration.ofSeconds(5));
        return new OllamaAiProvider(new OllamaClient(settings, new AiMetrics(new SimpleMeterRegistry())), settings);
    }

    private void replyContent(String content) {
        server.reply(200, Json.MAPPER.writeValueAsString(Map.of("message", Map.of("role", "assistant",
                "content", content))));
    }

    @Test
    void sendsLegacyChatRequest() {
        replyContent("{\"questions\":[\"Q1\", {\"question\":\"Q2\"}, \"  \"]}");
        assertThat(provider.generateQuestions("HR", "Dev", "JUNIOR", 2)).containsExactly("Q1", "Q2");

        var request = server.last();
        assertThat(request.path()).isEqualTo("/api/chat");
        JsonNode body = Json.parse(request.body());
        assertThat(body.get("model").stringValue()).isEqualTo("mistral:7b");
        assertThat(body.get("stream").booleanValue()).isFalse();
        assertThat(body.get("format").stringValue()).isEqualTo("json");
        assertThat(body.get("options").get("temperature").doubleValue()).isEqualTo(0.75);
        assertThat(body.get("options").get("num_predict").intValue()).isEqualTo(1500);
        assertThat(body.get("messages").get(0).get("role").stringValue()).isEqualTo("system");
        assertThat(body.get("messages").get(1).get("content").stringValue())
                .startsWith("Generate exactly 2 interview questions for a JUNIOR-level Dev candidate.");
    }

    @Test
    void extractsJsonFromNoisyContent() {
        replyContent("Sure! ```json\n{\"relevanceScore\": \"7.5\", \"strengths\": \"clear {braces}\"}\n``` hope it helps");
        var evaluation = provider.evaluateAnswer("Q", "A", "Dev", "HR");
        assertThat(evaluation.relevanceScore()).isEqualTo(7.5f);
        assertThat(evaluation.clarityScore()).as("champ absent : 5 par défaut").isEqualTo(5f);
        assertThat(evaluation.strengths()).isEqualTo("clear {braces}");
        assertThat(evaluation.shortComment()).isEmpty();
    }

    @Test
    void everyFailureIsAbsorbedWithLegacyFallbacks() throws IOException {
        int closedPort;
        try (ServerSocket socket = new ServerSocket(0)) {
            closedPort = socket.getLocalPort();
        }
        OllamaAiProvider down = provider("http://127.0.0.1:" + closedPort);
        assertThat(down.generateQuestions("HR", "Dev", "MID", 3)).isEqualTo(Fallbacks.QUESTIONS);
        assertThat(down.evaluateAnswer("Q", "A", "Dev", "HR")).isEqualTo(Fallbacks.EVALUATION);
        assertThat(down.generateAdaptiveQuestion("HR", "Dev", AdaptiveLevel.ADVANCED, List.of()).aiDifficulty())
                .isEqualTo("advanced");
        assertThat(down.analyzeAnswer("Q", null, "A")).isEqualTo(Fallbacks.ANALYSIS);
        assertThat(down.writeFeedback("Q", "A", null, Fallbacks.ANALYSIS)).isEqualTo(Fallbacks.NARRATIVE);
        assertThat(down.summarizeSession(List.of())).isEqualTo(Fallbacks.SUMMARY);
        assertThat(down.analyzeCv("cv")).isEqualTo(Fallbacks.CV);
        assertThat(down.ping()).isFalse();
    }

    @Test
    void clientReportsLegacyErrorMessages() throws IOException {
        int closedPort;
        try (ServerSocket socket = new ServerSocket(0)) {
            closedPort = socket.getLocalPort();
        }
        var settings = new OllamaSettings("http://127.0.0.1:" + closedPort, "m", Duration.ofSeconds(2),
                Duration.ofSeconds(5));
        var client = new OllamaClient(settings, new AiMetrics(new SimpleMeterRegistry()));
        assertThatThrownBy(() -> client.call("s", "u", 0.1, "ping"))
                .isInstanceOf(AiUnavailableException.class)
                .hasMessage("Ollama server is unreachable. Make sure Ollama is running: ollama serve");

        server.reply(404, "model not found");
        var client2 = new OllamaClient(new OllamaSettings(server.url(), "m", Duration.ofSeconds(2),
                Duration.ofSeconds(5)), new AiMetrics(new SimpleMeterRegistry()));
        assertThatThrownBy(() -> client2.call("s", "u", 0.1, "ping"))
                .hasMessage("Ollama returned HTTP 404: model not found");
    }

    @Test
    void cvUsesFieldDefaultsAndTruncatesAt4000() {
        replyContent("{\"position\":\"Nurse\"}");
        var cv = provider.analyzeCv("y".repeat(5000));
        assertThat(cv.type()).isEqualTo("HR");
        assertThat(cv.position()).isEqualTo("Nurse");
        assertThat(cv.difficulty()).isEqualTo("MID");
        assertThat(server.last().body()).contains("y".repeat(4000) + "\\n[... truncated ...]");
    }

    @Test
    void detailedFeedbackPromptOrderDiffersFromClaude() {
        replyContent("{\"next_difficulty\":\"harder\"}");
        provider.writeFeedback("The Q", "The A", "Java", Fallbacks.ANALYSIS);
        assertThat(server.last().body()).contains("Question: The Q\\nCandidate's answer: The A\\n"
                + "Scores: Relevance 50/100, Clarity 50/100, Depth 50/100, Vocabulary 50/100, Examples 50/100");
    }
}
