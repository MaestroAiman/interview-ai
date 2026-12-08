package com.pfa.interviewai.domain.model.session;

import com.pfa.interviewai.domain.support.Lists;

import java.util.List;

/**
 * Synthèse de fin de session produite par l'IA. {@code overallScore} est sur 100
 * quand la synthèse est renvoyée au client (score de session x 10).
 */
public record SessionSummary(
        float overallScore,
        String globalAssessment,
        List<String> topStrengths,
        List<String> priorityImprovements,
        List<String> recommendedResources,
        String readinessLevel) {

    public SessionSummary {
        topStrengths = Lists.immutable(topStrengths);
        priorityImprovements = Lists.immutable(priorityImprovements);
        recommendedResources = Lists.immutable(recommendedResources);
    }

    public SessionSummary withOverallScore(float score) {
        return new SessionSummary(score, globalAssessment, topStrengths, priorityImprovements,
                recommendedResources, readinessLevel);
    }
}
