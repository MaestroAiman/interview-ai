package com.pfa.interviewai.adapter.in.rest.dto;

import java.util.List;

/** Synthèse de fin de session ; overallScore est sur 100. */
public record SessionSummaryJson(
        float overallScore,
        String globalAssessment,
        List<String> topStrengths,
        List<String> priorityImprovements,
        List<String> recommendedResources,
        String readinessLevel) {
}
