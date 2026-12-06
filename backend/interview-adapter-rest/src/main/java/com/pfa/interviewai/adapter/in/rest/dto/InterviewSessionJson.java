package com.pfa.interviewai.adapter.in.rest.dto;

import java.util.List;

/** Session (§4.2) : enums par leur nom, moyennes sur 10, champs {@code formatted*} du legacy. */
public record InterviewSessionJson(
        String id,
        String userId,
        String type,
        String position,
        String difficulty,
        String status,
        int questionCount,
        float overallScore,
        float relevanceAvg,
        float clarityAvg,
        float sentimentAvg,
        String startedAt,
        String endedAt,
        String globalAssessment,
        List<String> topStrengths,
        List<String> priorityImprovements,
        List<String> recommendedResources,
        String readinessLevel,
        String formattedOverallScore,
        String formattedRelevanceAvg,
        String formattedClarityAvg,
        String formattedSentimentAvg) {
}
