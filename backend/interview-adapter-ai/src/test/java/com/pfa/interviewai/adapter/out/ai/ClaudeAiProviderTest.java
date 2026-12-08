package com.pfa.interviewai.adapter.out.ai;

import com.pfa.interviewai.adapter.out.ai.claude.ClaudeAiProvider;
import com.pfa.interviewai.adapter.out.ai.claude.ClaudeClient;
import com.pfa.interviewai.adapter.out.ai.claude.ClaudeSettings;
import com.pfa.interviewai.adapter.out.ai.fallback.Fallbacks;
import com.pfa.interviewai.adapter.out.ai.metrics.AiMetrics;
import com.pfa.interviewai.adapter.out.ai.parsing.Json;
import com.pfa.interviewai.domain.exception.AiUnavailableException;
import com.pfa.interviewai.domain.model.ai.AdaptiveLevel;
import com.pfa.interviewai.domain.model.ai.AnswerAnalysis;
import com.pfa.interviewai.domain.model.ai.QaPair;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import java.io.IOException;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ClaudeAiProviderTest {

    private FakeHttpServer server;
    private final SimpleMeterRegistry meters = new SimpleMeterRegistry();
    private final AtomicReference<String> apiKey = new AtomicReference<>("sk-test");
    private ClaudeAiProvider provider;

    @BeforeEach
    void setUp() throws IOException {
        server = new FakeHttpServer();
        var settings = new ClaudeSettings(apiKey::get, "claude-sonnet-4-6", 1500, Duration.ofSeconds(5),
                server.url() + "/v1/messages", "2023-06-01");
        provider = new ClaudeAiProvider(new ClaudeClient(settings, HttpClient.newHttpClient(),
                new AiMetrics(meters)), settings.model());
    }

    @AfterEach
    void tearDown() {
        server.close();
    }

    /** Enveloppe de l'API Messages autour d'un texte. */
    private void replyText(String text) {
        server.reply(200, Json.MAPPER.writeValueAsString(Map.of("content", List.of(Map.of("type", "text",
                "text", text)))));
    }

    @Test
    void sendsLegacyRequestShape() {
        replyText("[\"Q1\", \"Q2\"]");
        assertThat(provider.generateQuestions("TECHNICAL", "Dev", "MID", 2)).containsExactly("Q1", "Q2");

        var request = server.last();
        assertThat(request.path()).isEqualTo("/v1/messages");
        assertThat(request.header("x-api-key")).isEqualTo("sk-test");
        assertThat(request.header("anthropic-version")).isEqualTo("2023-06-01");
        JsonNode body = Json.parse(request.body());
        assertThat(body.get("model").stringValue()).isEqualTo("claude-sonnet-4-6");
        assertThat(body.get("max_tokens").intValue()).isEqualTo(1500);
        assertThat(body.has("system")).as("pas de prompt système pour generateQuestions").isFalse();
        assertThat(body.get("messages").get(0).get("content").stringValue())
                .startsWith("You are an expert interviewer. Generate exactly 2 interview questions\n"
                        + "for a MID-level Dev candidate. Interview type: TECHNICAL.");
    }

    @Test
    void adaptiveQuestionUsesSystemPromptAndAskedList() {
        replyText("{\"question\":\"Explain GC\",\"difficulty\":\"advanced\",\"category\":\"Java\","
                + "\"estimated_duration_seconds\":90,\"expected_keywords\":[\"heap\"]}");
        var q = provider.generateAdaptiveQuestion("TECHNICAL", "Dev", AdaptiveLevel.ADVANCED,
                List.of("What is Java? [category: Java]"));
        assertThat(q.content()).isEqualTo("Explain GC");
        assertThat(q.estimatedDurationSeconds()).isEqualTo(90);
        assertThat(q.expectedKeywords()).containsExactly("heap");

        JsonNode body = Json.parse(server.last().body());
        assertThat(body.get("system").stringValue()).startsWith("You are an AI interview assistant.");
        assertThat(body.get("messages").get(0).get("content").stringValue())
                .contains("Difficulty level: advanced")
                .contains("1. What is Java? [category: Java]\n");
    }

    @Test
    void detailedAnalysisAndFeedbackScales() {
        replyText("{\"scores\":{\"relevance\":80,\"clarity\":70,\"depth\":60,\"vocabulary\":50,\"examples\":40},"
                + "\"global_score\":65,\"level_assessment\":\"senior\",\"key_strengths\":[\"a\"],"
                + "\"critical_gaps\":[\"b\"]}");
        AnswerAnalysis a = provider.analyzeAnswer("Q", null, "A");
        assertThat(a.relevanceScore()).isEqualTo(8f);
        assertThat(a.overallScore()).isEqualTo(6.5f);
        assertThat(a.levelAssessment()).isEqualTo("senior");
        assertThat(server.last().body()).contains("Question category: General");

        replyText("{\"positive_points\":\"good\",\"concrete_advice\":\"practice\",\"example_answer\":\"ex\"}");
        var narrative = provider.writeFeedback("Q", "A", "Java", a);
        assertThat(narrative.strengths()).isEqualTo("good");
        assertThat(narrative.shortComment()).isEqualTo("practice");
        assertThat(narrative.nextDifficulty()).isEqualTo("same");
        assertThat(server.last().body())
                .contains("Relevance: 80/100, Clarity: 70/100, Depth: 60/100, Vocabulary: 50/100, Examples: 40/100");
    }

    @Test
    void unparsableAnswersFallBackLikeTheLegacy() {
        replyText("not json");
        assertThat(provider.generateQuestions("HR", "Dev", "MID", 3)).isEqualTo(Fallbacks.QUESTIONS);
        replyText("{\"relevanceScore\": 7}");
        assertThat(provider.evaluateAnswer("Q", "A", "Dev", "HR")).isEqualTo(Fallbacks.EVALUATION);
        replyText("{}");
        assertThat(provider.generateAdaptiveQuestion("HR", "Dev", AdaptiveLevel.BEGINNER, List.of()))
                .isEqualTo(Fallbacks.adaptiveQuestion(AdaptiveLevel.BEGINNER));
        replyText("{\"scores\":{}}");
        assertThat(provider.analyzeAnswer("Q", "C", "A")).isEqualTo(Fallbacks.ANALYSIS);
        replyText("{\"global_assessment\":\"x\"}");
        assertThat(provider.summarizeSession(List.of(new QaPair("Q", "A", 80f)))).isEqualTo(Fallbacks.SUMMARY);
        assertThat(server.last().body()).contains("Q1: Q\\nA1: A\\nScore: 80.0/100");
    }

    @Test
    void transportErrorsPropagateAsAiUnavailable() {
        server.reply(529, "overloaded");
        assertThatThrownBy(() -> provider.generateQuestions("HR", "Dev", "MID", 3))
                .isInstanceOf(AiUnavailableException.class)
                .hasMessage("Claude API call failed: Anthropic API returned 529: overloaded");

        apiKey.set("");
        assertThatThrownBy(() -> provider.analyzeAnswer("Q", "C", "A"))
                .isInstanceOf(AiUnavailableException.class)
                .hasMessageContaining("ANTHROPIC_API_KEY environment variable is not set");
        assertThat(provider.ping()).isFalse();
    }

    @Test
    void cvAnalysisStripsFencesTruncatesAndFailsOnBadJson() {
        replyText("```json\n{\"type\":\"TECHNICAL\",\"position\":\"Dev\",\"difficulty\":\"SENIOR\"}\n```");
        var cv = provider.analyzeCv("x".repeat(13_000));
        assertThat(cv.type()).isEqualTo("TECHNICAL");
        assertThat(cv.reasoning()).isEmpty();
        assertThat(server.last().body()).contains("x".repeat(12_000) + "\\n[... truncated ...]")
                .doesNotContain("x".repeat(12_001));

        replyText("{\"type\":\"HR\"}");
        assertThatThrownBy(() -> provider.analyzeCv("cv"))
                .isNotInstanceOf(AiUnavailableException.class)
                .hasMessage("CV analysis failed: could not parse AI response");
    }

    @Test
    void pingAndMetrics() {
        replyText("{\"status\":\"ok\"}");
        assertThat(provider.ping()).isTrue();
        server.reply(500, "boom");
        assertThat(provider.ping()).isFalse();

        assertThat(meters.get("ai.requests").tags("provider", "claude", "operation", "ping", "status", "success")
                .counter().count()).isEqualTo(1);
        assertThat(meters.get("ai.requests").tags("status", "error").counter().count()).isEqualTo(1);
        assertThat(meters.get("ai.request.duration").tags("operation", "ping").timer().count()).isEqualTo(2);
        assertThat(meters.get("ai.prompt.length").summary().totalAmount()).isEqualTo(2 * "Respond with: {\"status\":\"ok\"}".length());
    }
}
