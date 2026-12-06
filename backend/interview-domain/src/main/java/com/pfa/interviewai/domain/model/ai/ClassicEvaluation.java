package com.pfa.interviewai.domain.model.ai;

/** Évaluation du parcours classique : quatre scores sur 10 et quatre textes. */
public record ClassicEvaluation(
        float relevanceScore,
        float clarityScore,
        float sentimentScore,
        float overallScore,
        String strengths,
        String improvements,
        String suggestedAnswer,
        String shortComment) {
}
