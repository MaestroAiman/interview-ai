package com.pfa.interviewai.domain.model.ai;

import com.pfa.interviewai.domain.support.Lists;

import java.util.List;

/**
 * Étape 1 du mode adaptatif : analyse chiffrée d'une réponse.
 * relevance, clarity et overall sont sur 10 ; depth, vocabulary, examples et global sur 100.
 */
public record AnswerAnalysis(
        float relevanceScore,
        float clarityScore,
        float overallScore,
        float depthScore,
        float vocabularyScore,
        float examplesScore,
        float globalScore,
        String levelAssessment,
        List<String> keyStrengths,
        List<String> criticalGaps) {

    public AnswerAnalysis {
        keyStrengths = Lists.immutable(keyStrengths);
        criticalGaps = Lists.immutable(criticalGaps);
    }
}
