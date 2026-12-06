package com.pfa.interviewai.domain.model.feedback;

import com.pfa.interviewai.domain.model.ai.AnswerAnalysis;
import com.pfa.interviewai.domain.model.ai.ClassicEvaluation;
import com.pfa.interviewai.domain.model.ai.FeedbackNarrative;
import com.pfa.interviewai.domain.support.Lists;

import java.util.List;

/**
 * Retour sur une réponse. Champs identiques au legacy (relevance, clarity, sentiment et overall sur 10 ;
 * depth, vocabulary, examples et global sur 100).
 */
public record Feedback(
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
        String nextDifficulty) {

    public Feedback {
        keyStrengths = Lists.immutable(keyStrengths);
        criticalGaps = Lists.immutable(criticalGaps);
    }

    /** Mode adaptatif : scores de l'analyse, textes de la narration, sentiment à 0 (comme le legacy). */
    public static Feedback fromAdaptive(String id, String sessionId, String questionId, String answerText,
                                        AnswerAnalysis a, FeedbackNarrative n) {
        return new Feedback(id, sessionId, questionId, answerText,
                a.relevanceScore(), a.clarityScore(), 0f, a.overallScore(),
                n.strengths(), n.improvements(), n.suggestedAnswer(), n.shortComment(),
                a.depthScore(), a.vocabularyScore(), a.examplesScore(), a.globalScore(),
                a.levelAssessment(), a.keyStrengths(), a.criticalGaps(),
                n.positivePoints(), n.improvementPoints(), n.concreteAdvice(), n.exampleAnswer(),
                n.nextDifficulty());
    }

    /** Parcours classique : les champs adaptatifs restent vides. */
    public static Feedback fromClassic(String id, String sessionId, String questionId, String answerText,
                                       ClassicEvaluation e) {
        return new Feedback(id, sessionId, questionId, answerText,
                e.relevanceScore(), e.clarityScore(), e.sentimentScore(), e.overallScore(),
                e.strengths(), e.improvements(), e.suggestedAnswer(), e.shortComment(),
                0f, 0f, 0f, 0f, null, List.of(), List.of(), null, null, null, null, null);
    }
}
