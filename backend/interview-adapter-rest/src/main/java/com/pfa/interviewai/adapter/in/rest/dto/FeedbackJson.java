package com.pfa.interviewai.adapter.in.rest.dto;

import java.util.List;

/**
 * Feedback (§4.2), avec les champs {@code formatted*} que produisaient les getters du legacy
 * (« %.1f », en Locale.ROOT : A7).
 */
public record FeedbackJson(
        String id,
        String sessionId,
        String questionId,
        String answerText,
        float relevanceScore,
        float clarityScore,
        float sentimentScore,
        float overallScore,
        String strengths,
        String improvements,
        String suggestedAnswer,
        String shortComment,
        float depthScore,
        float vocabularyScore,
        float examplesScore,
        float globalScore,
        String levelAssessment,
        List<String> keyStrengths,
        List<String> criticalGaps,
        String positivePoints,
        String improvementPoints,
        String concreteAdvice,
        String exampleAnswer,
        String nextDifficulty,
        String formattedOverallScore,
        String formattedRelevanceScore,
        String formattedClarityScore,
        String formattedSentimentScore) {
}
