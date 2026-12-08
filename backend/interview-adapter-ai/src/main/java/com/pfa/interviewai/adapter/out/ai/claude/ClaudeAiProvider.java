package com.pfa.interviewai.adapter.out.ai.claude;

import com.pfa.interviewai.adapter.out.ai.fallback.Fallbacks;
import com.pfa.interviewai.adapter.out.ai.parsing.Json;
import com.pfa.interviewai.adapter.out.ai.parsing.JsonExtraction;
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

import static com.pfa.interviewai.adapter.out.ai.parsing.Json.required;
import static com.pfa.interviewai.adapter.out.ai.parsing.Json.requiredFloat;
import static com.pfa.interviewai.adapter.out.ai.parsing.Json.text;
import static com.pfa.interviewai.adapter.out.ai.prompt.ClaudePrompts.ADAPTIVE_QUESTION;
import static com.pfa.interviewai.adapter.out.ai.prompt.ClaudePrompts.ANALYZE_ANSWER;
import static com.pfa.interviewai.adapter.out.ai.prompt.ClaudePrompts.ANALYZE_ANSWER_DETAILED;
import static com.pfa.interviewai.adapter.out.ai.prompt.ClaudePrompts.ANALYZE_CV;
import static com.pfa.interviewai.adapter.out.ai.prompt.ClaudePrompts.DETAILED_FEEDBACK;
import static com.pfa.interviewai.adapter.out.ai.prompt.ClaudePrompts.GENERATE_QUESTIONS;
import static com.pfa.interviewai.adapter.out.ai.prompt.ClaudePrompts.JSON_SYSTEM_PROMPT;
import static com.pfa.interviewai.adapter.out.ai.prompt.ClaudePrompts.SESSION_SUMMARY;

/**
 * Claude : les erreurs de transport remontent (AiUnavailableException, donc 503) ; une réponse
 * illisible donne le repli du legacy, sauf pour l'analyse de CV qui échoue (502).
 */
public class ClaudeAiProvider implements AiProvider {

    private static final Logger log = LoggerFactory.getLogger(ClaudeAiProvider.class);
    static final int CV_MAX_CHARS = 12_000;

    private final ClaudeClient client;
    private final String model;

    public ClaudeAiProvider(ClaudeClient client, String model) {
        this.client = client;
        this.model = model;
    }

    @Override
    public AiProviderName name() {
        return AiProviderName.CLAUDE;
    }

    @Override
    public String model() {
        return model;
    }

    @Override
    public String endpointUrl() {
        return null;
    }

    @Override
    public List<String> generateQuestions(String type, String position, String difficulty, int count) {
        String response = client.call("", format(GENERATE_QUESTIONS, count, difficulty, position, type),
                "generate_questions");
        return parseOr(response, "generateQuestions", raw -> {
            List<String> questions = new ArrayList<>();
            Json.parse(raw).forEach(q -> questions.add(text(q)));
            return questions;
        }, () -> Fallbacks.QUESTIONS);
    }

    @Override
    public ClassicEvaluation evaluateAnswer(String question, String answerText, String position, String type) {
        String response = client.call("", format(ANALYZE_ANSWER, position, type, question, answerText),
                "analyze_answer");
        return parseOr(response, "analyzeAnswer", raw -> {
            JsonNode n = Json.parse(raw);
            return new ClassicEvaluation(requiredFloat(n, "relevanceScore"), requiredFloat(n, "clarityScore"),
                    requiredFloat(n, "sentimentScore"), requiredFloat(n, "overallScore"),
                    text(required(n, "strengths")), text(required(n, "improvements")),
                    text(required(n, "suggestedAnswer")), text(required(n, "shortComment")));
        }, () -> Fallbacks.EVALUATION);
    }

    @Override
    public GeneratedQuestion generateAdaptiveQuestion(String type, String position, AdaptiveLevel level,
                                                      List<String> askedQuestions) {
        String prompt = format(ADAPTIVE_QUESTION, type, position, level.promptValue(), askedList(askedQuestions));
        String response = client.call(JSON_SYSTEM_PROMPT, prompt, "adaptive_question");
        return parseOr(response, "generateAdaptiveQuestion", raw -> ResponseParsers.adaptiveQuestion(raw, level),
                () -> Fallbacks.adaptiveQuestion(level));
    }

    @Override
    public AnswerAnalysis analyzeAnswer(String question, String category, String answerText) {
        String prompt = format(ANALYZE_ANSWER_DETAILED, orGeneral(category), question, answerText);
        String response = client.call(JSON_SYSTEM_PROMPT, prompt, "analyze_answer_detailed");
        return parseOr(response, "analyzeAnswerDetailed", ResponseParsers::answerAnalysis, () -> Fallbacks.ANALYSIS);
    }

    @Override
    public FeedbackNarrative writeFeedback(String question, String answerText, String category,
                                           AnswerAnalysis a) {
        String prompt = format(DETAILED_FEEDBACK, orGeneral(category), question, answerText,
                a.relevanceScore() * 10, a.clarityScore() * 10, a.depthScore(), a.vocabularyScore(),
                a.examplesScore());
        String response = client.call(JSON_SYSTEM_PROMPT, prompt, "detailed_feedback");
        return parseOr(response, "generateDetailedFeedback", ResponseParsers::narrative, () -> Fallbacks.NARRATIVE);
    }

    @Override
    public SessionSummary summarizeSession(List<QaPair> qaPairs) {
        String response = client.call(JSON_SYSTEM_PROMPT, format(SESSION_SUMMARY, qaContext(qaPairs)),
                "session_summary");
        return parseOr(response, "generateSessionSummary", ResponseParsers::summary, () -> Fallbacks.SUMMARY);
    }

    /** Comme le legacy : toute erreur, clé absente comprise, donne simplement « injoignable ». */
    @Override
    public boolean ping() {
        try {
            return ResponseParsers.pingOk(client.call(JSON_SYSTEM_PROMPT, "Respond with: {\"status\":\"ok\"}",
                    "ping"));
        } catch (RuntimeException e) {
            log.warn("Claude API ping failed: {}", e.getMessage());
            return false;
        }
    }

    @Override
    public CvRecommendation analyzeCv(String cvText) {
        String truncated = cvText.length() > CV_MAX_CHARS
                ? cvText.substring(0, CV_MAX_CHARS) + "\n[... truncated ...]"
                : cvText;
        String response = client.call(JSON_SYSTEM_PROMPT, format(ANALYZE_CV, truncated), "analyze_cv");
        try {
            JsonNode n = Json.parse(JsonExtraction.stripCodeFences(response));
            return new CvRecommendation(text(required(n, "type")), text(required(n, "position")),
                    text(required(n, "difficulty")), text(n, "reasoning", ""));
        } catch (RuntimeException e) {
            log.warn("analyzeCv parse failed: {}", e.getMessage());
            throw new IllegalStateException("CV analysis failed: could not parse AI response", e);
        }
    }

    static String format(String template, Object... args) {
        return String.format(Locale.ROOT, template, args);
    }

    static String orGeneral(String category) {
        return category != null ? category : "General";
    }

    /** Liste numérotée des questions déjà posées, ou « (none yet) ». */
    public static String askedList(List<String> asked) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < asked.size(); i++) {
            sb.append(i + 1).append(". ").append(asked.get(i)).append("\n");
        }
        return sb.length() > 0 ? sb.toString() : "(none yet)";
    }

    /** Contexte de la synthèse : « Qn: …\nAn: …\nScore: x/100\n\n ». */
    public static String qaContext(List<QaPair> pairs) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < pairs.size(); i++) {
            QaPair p = pairs.get(i);
            sb.append("Q").append(i + 1).append(": ").append(p.question()).append("\n");
            sb.append("A").append(i + 1).append(": ").append(p.answer()).append("\n");
            sb.append("Score: ").append(p.globalScore()).append("/100\n\n");
        }
        return sb.toString();
    }

    private static <T> T parseOr(String raw, String operation, Function<String, T> parser, Supplier<T> fallback) {
        try {
            return parser.apply(raw);
        } catch (RuntimeException e) {
            log.warn("{} parse failed: {}", operation, e.getMessage());
            return fallback.get();
        }
    }
}
