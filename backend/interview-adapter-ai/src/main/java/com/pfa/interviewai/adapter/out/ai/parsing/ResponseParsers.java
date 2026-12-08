package com.pfa.interviewai.adapter.out.ai.parsing;

import com.pfa.interviewai.domain.model.ai.AdaptiveLevel;
import com.pfa.interviewai.domain.model.ai.AnswerAnalysis;
import com.pfa.interviewai.domain.model.ai.FeedbackNarrative;
import com.pfa.interviewai.domain.model.question.GeneratedQuestion;
import com.pfa.interviewai.domain.model.session.SessionSummary;
import tools.jackson.databind.JsonNode;

import static com.pfa.interviewai.adapter.out.ai.parsing.Json.intOr;
import static com.pfa.interviewai.adapter.out.ai.parsing.Json.required;
import static com.pfa.interviewai.adapter.out.ai.parsing.Json.requiredFloat;
import static com.pfa.interviewai.adapter.out.ai.parsing.Json.strings;
import static com.pfa.interviewai.adapter.out.ai.parsing.Json.text;

/** Lectures communes à Claude et Ollama (code identique dans les deux services du legacy). */
public final class ResponseParsers {

    private ResponseParsers() {
    }

    public static GeneratedQuestion adaptiveQuestion(String raw, AdaptiveLevel requested) {
        JsonNode node = Json.parse(raw);
        return new GeneratedQuestion(
                text(required(node, "question")),
                text(node, "category", "General"),
                text(node, "difficulty", requested.promptValue()),
                intOr(node, "estimated_duration_seconds", 120),
                strings(node, "expected_keywords"));
    }

    /** Scores sur 100 ; relevance et clarity ramenées sur 10, overall = global / 10. */
    public static AnswerAnalysis answerAnalysis(String raw) {
        JsonNode node = Json.parse(raw);
        JsonNode scores = required(node, "scores");
        float relevance = requiredFloat(scores, "relevance");
        float clarity = requiredFloat(scores, "clarity");
        float depth = requiredFloat(scores, "depth");
        float vocabulary = requiredFloat(scores, "vocabulary");
        float examples = requiredFloat(scores, "examples");
        float global = requiredFloat(node, "global_score");
        return new AnswerAnalysis(relevance / 10f, clarity / 10f, global / 10f, depth, vocabulary, examples, global,
                text(node, "level_assessment", "mid"),
                strings(node, "key_strengths"), strings(node, "critical_gaps"));
    }

    public static FeedbackNarrative narrative(String raw) {
        JsonNode node = Json.parse(raw);
        return FeedbackNarrative.of(
                text(node, "positive_points", ""),
                text(node, "improvement_points", ""),
                text(node, "concrete_advice", ""),
                text(node, "example_answer", ""),
                text(node, "next_difficulty", "same"));
    }

    public static SessionSummary summary(String raw) {
        JsonNode node = Json.parse(raw);
        return new SessionSummary(
                requiredFloat(node, "overall_score"),
                text(node, "global_assessment", ""),
                strings(node, "top_strengths"),
                strings(node, "priority_improvements"),
                strings(node, "recommended_resources"),
                text(node, "readiness_level", "almost_ready"));
    }

    public static boolean pingOk(String raw) {
        JsonNode node = Json.parse(raw);
        return node.has("status") && "ok".equals(text(node.get("status")));
    }
}
