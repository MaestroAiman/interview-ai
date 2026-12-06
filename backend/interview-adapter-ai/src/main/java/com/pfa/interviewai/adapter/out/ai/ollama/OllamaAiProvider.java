package com.pfa.interviewai.adapter.out.ai.ollama;

import com.pfa.interviewai.adapter.out.ai.claude.ClaudeAiProvider;
import com.pfa.interviewai.adapter.out.ai.fallback.Fallbacks;
import com.pfa.interviewai.adapter.out.ai.parsing.Json;
import com.pfa.interviewai.adapter.out.ai.parsing.ResponseParsers;
import com.pfa.interviewai.application.port.out.AiProvider;
import com.pfa.interviewai.domain.model.ai.AdaptiveLevel;
import com.pfa.interviewai.domain.model.ai.AiProviderName;
import com.pfa.interviewai.domain.model.ai.AnswerAnalysis;
import com.pfa.interviewai.domain.model.ai.ClassicEvaluation;
import com.pfa.interviewai.domain.model.ai.FeedbackNarrative;
import com.pfa.interviewai.domain.model.ai.QaPair;
import com.pfa.interviewai.domain.model.cv.CvRecommendation;
import com.pfa.interviewai.domain.model.question.GeneratedQuestion;
import com.pfa.interviewai.domain.model.session.SessionSummary;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.function.Supplier;

import static com.pfa.interviewai.adapter.out.ai.parsing.Json.floatOr;
import static com.pfa.interviewai.adapter.out.ai.parsing.Json.text;
import static com.pfa.interviewai.adapter.out.ai.prompt.OllamaPrompts.ADAPTIVE_QUESTION;
import static com.pfa.interviewai.adapter.out.ai.prompt.OllamaPrompts.ANALYZE_ANSWER;
import static com.pfa.interviewai.adapter.out.ai.prompt.OllamaPrompts.ANALYZE_ANSWER_DETAILED;
import static com.pfa.interviewai.adapter.out.ai.prompt.OllamaPrompts.ANALYZE_CV;
import static com.pfa.interviewai.adapter.out.ai.prompt.OllamaPrompts.DETAILED_FEEDBACK;
import static com.pfa.interviewai.adapter.out.ai.prompt.OllamaPrompts.GENERATE_QUESTIONS;
import static com.pfa.interviewai.adapter.out.ai.prompt.OllamaPrompts.SESSION_SUMMARY;
import static com.pfa.interviewai.adapter.out.ai.prompt.OllamaPrompts.SYSTEM_PROMPT;

/**
 * Ollama : comme le legacy, toute erreur (réseau comprise) est absorbée et remplacée par une valeur
 * de repli ; l'appelant n'a jamais d'exception. C'est l'asymétrie voulue avec Claude.
 */
public class OllamaAiProvider implements AiProvider {

    private static final Logger log = LoggerFactory.getLogger(OllamaAiProvider.class);
    static final int CV_MAX_CHARS = 4_000;

    private final OllamaClient client;
    private final OllamaSettings settings;

    public OllamaAiProvider(OllamaClient client, OllamaSettings settings) {
        this.client = client;
        this.settings = settings;
    }

    @Override
    public AiProviderName name() {
        return AiProviderName.OLLAMA;
    }

    @Override
    public String model() {
        return settings.model();
    }

    @Override
    public String endpointUrl() {
        return settings.url();
    }

    @Override
    public List<String> generateQuestions(String type, String position, String difficulty, int count) {
        return attempt("generateQuestions", format(GENERATE_QUESTIONS, count, difficulty, position, type),
                Temperatures.QUESTION_GEN, "generate_questions", raw -> {
                    List<String> questions = new ArrayList<>();
                    JsonNode array = Json.parse(raw).get("questions");
                    if (array != null && array.isArray()) {
                        array.forEach(q -> {
                            String text = q.isObject() && q.has("question") ? text(q.get("question")) : text(q);
                            if (text != null && !text.isBlank()) {
                                questions.add(text);
                            }
                        });
                    }
                    return questions;
                }, () -> Fallbacks.QUESTIONS);
    }

    @Override
    public ClassicEvaluation evaluateAnswer(String question, String answerText, String position, String type) {
        return attempt("analyzeAnswer", format(ANALYZE_ANSWER, position, type, question, answerText),
                Temperatures.EVALUATION, "analyze_answer", raw -> {
                    JsonNode n = Json.parse(raw);
                    return new ClassicEvaluation(floatOr(n, "relevanceScore", 5f), floatOr(n, "clarityScore", 5f),
                            floatOr(n, "sentimentScore", 5f), floatOr(n, "overallScore", 5f),
                            text(n, "strengths", ""), text(n, "improvements", ""),
                            text(n, "suggestedAnswer", ""), text(n, "shortComment", ""));
                }, () -> Fallbacks.EVALUATION);
    }

    @Override
    public GeneratedQuestion generateAdaptiveQuestion(String type, String position, AdaptiveLevel level,
                                                      List<String> askedQuestions) {
        String prompt = format(ADAPTIVE_QUESTION, type, position, level.promptValue(),
                ClaudeAiProvider.askedList(askedQuestions));
        return attempt("generateAdaptiveQuestion", prompt, Temperatures.QUESTION_GEN, "adaptive_question",
                raw -> ResponseParsers.adaptiveQuestion(raw, level), () -> Fallbacks.adaptiveQuestion(level));
    }

    @Override
    public AnswerAnalysis analyzeAnswer(String question, String category, String answerText) {
        String prompt = format(ANALYZE_ANSWER_DETAILED, question, category != null ? category : "General",
                answerText);
        return attempt("analyzeAnswerDetailed", prompt, Temperatures.EVALUATION, "analyze_answer_detailed",
                ResponseParsers::answerAnalysis, () -> Fallbacks.ANALYSIS);
    }

    @Override
    public FeedbackNarrative writeFeedback(String question, String answerText, String category,
                                           AnswerAnalysis a) {
        String prompt = format(DETAILED_FEEDBACK, question, answerText, a.relevanceScore() * 10,
                a.clarityScore() * 10, a.depthScore(), a.vocabularyScore(), a.examplesScore());
        return attempt("generateDetailedFeedback", prompt, Temperatures.FEEDBACK, "detailed_feedback",
                ResponseParsers::narrative, () -> Fallbacks.NARRATIVE);
    }

    @Override
    public SessionSummary summarizeSession(List<QaPair> qaPairs) {
        return attempt("generateSessionSummary", format(SESSION_SUMMARY, ClaudeAiProvider.qaContext(qaPairs)),
                Temperatures.SUMMARY, "session_summary", ResponseParsers::summary, () -> Fallbacks.SUMMARY);
    }

    @Override
    public boolean ping() {
        return attempt("ping", "Respond with: {\"status\":\"ok\"}", Temperatures.STRICT, "ping",
                ResponseParsers::pingOk, () -> false);
    }

    @Override
    public CvRecommendation analyzeCv(String cvText) {
        String truncated = cvText.length() > CV_MAX_CHARS
                ? cvText.substring(0, CV_MAX_CHARS) + "\n[... truncated ...]"
                : cvText;
        return attempt("analyzeCv", format(ANALYZE_CV, truncated), Temperatures.STRICT, "analyze_cv", raw -> {
            JsonNode n = Json.parse(raw);
            return new CvRecommendation(text(n, "type", "HR"), text(n, "position", "Professional"),
                    text(n, "difficulty", "MID"), text(n, "reasoning", ""));
        }, () -> Fallbacks.CV);
    }

    private <T> T attempt(String label, String prompt, double temperature, String operation,
                          Function<String, T> parser, Supplier<T> fallback) {
        try {
            return parser.apply(client.call(SYSTEM_PROMPT, prompt, temperature, operation));
        } catch (RuntimeException e) {
            log.warn("{} failed: {}", label, e.getMessage());
            return fallback.get();
        }
    }

    private static String format(String template, Object... args) {
        return String.format(Locale.ROOT, template, args);
    }
}
