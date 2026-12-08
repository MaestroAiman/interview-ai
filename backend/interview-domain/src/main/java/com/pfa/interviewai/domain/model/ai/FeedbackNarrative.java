package com.pfa.interviewai.domain.model.ai;

/**
 * Étape 2 du mode adaptatif : retour rédigé. Les champs « classiques »
 * (strengths, improvements, suggestedAnswer, shortComment) sont conservés pour l'app Android.
 */
public record FeedbackNarrative(
        String positivePoints,
        String improvementPoints,
        String concreteAdvice,
        String exampleAnswer,
        String nextDifficulty,
        String strengths,
        String improvements,
        String suggestedAnswer,
        String shortComment) {

    /** Cas nominal du legacy : les champs classiques recopient les champs détaillés. */
    public static FeedbackNarrative of(String positivePoints, String improvementPoints, String concreteAdvice,
                                       String exampleAnswer, String nextDifficulty) {
        return new FeedbackNarrative(positivePoints, improvementPoints, concreteAdvice, exampleAnswer, nextDifficulty,
                positivePoints, improvementPoints, exampleAnswer, concreteAdvice);
    }
}
