package com.pfa.interviewai.domain.model.session;

import com.pfa.interviewai.domain.policy.ScoreAverages;
import com.pfa.interviewai.domain.support.Lists;

import java.util.List;
import java.util.Objects;

/**
 * Session d'entretien. Les moyennes sont sur 10 ; les dates sont des chaînes ISO-8601
 * (format {@code Instant.toString()}), comme dans la base Firestore existante.
 */
public record InterviewSession(
        String id,
        String userId,
        InterviewType type,
        String position,
        Difficulty difficulty,
        SessionStatus status,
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
        String readinessLevel) {

    public InterviewSession {
        topStrengths = Lists.immutable(topStrengths);
        priorityImprovements = Lists.immutable(priorityImprovements);
        recommendedResources = Lists.immutable(recommendedResources);
    }

    public static InterviewSession start(String id, String userId, InterviewType type, String position,
                                         Difficulty difficulty, int questionCount, String startedAt) {
        return new InterviewSession(id, userId, type, position, difficulty, SessionStatus.IN_PROGRESS,
                questionCount, 0f, 0f, 0f, 0f, startedAt, null, null,
                List.of(), List.of(), List.of(), null);
    }

    public boolean isOwnedBy(String candidateUserId) {
        return Objects.equals(userId, candidateUserId);
    }

    public boolean isInProgress() {
        return status == SessionStatus.IN_PROGRESS;
    }

    public boolean isCompleted() {
        return status == SessionStatus.COMPLETED;
    }

    /** Parcours classique : les quatre moyennes, sentiment compris. */
    public InterviewSession withClassicAverages(ScoreAverages a) {
        return new InterviewSession(id, userId, type, position, difficulty, status, questionCount,
                a.overall(), a.relevance(), a.clarity(), a.sentiment(), startedAt, endedAt,
                globalAssessment, topStrengths, priorityImprovements, recommendedResources, readinessLevel);
    }

    /** Parcours adaptatif : overall, relevance et clarity ; le sentiment n'est pas recalculé. */
    public InterviewSession withAdaptiveAverages(ScoreAverages a) {
        return new InterviewSession(id, userId, type, position, difficulty, status, questionCount,
                a.overall(), a.relevance(), a.clarity(), sentimentAvg, startedAt, endedAt,
                globalAssessment, topStrengths, priorityImprovements, recommendedResources, readinessLevel);
    }

    public InterviewSession completed(String endedAtIso) {
        return new InterviewSession(id, userId, type, position, difficulty, SessionStatus.COMPLETED, questionCount,
                overallScore, relevanceAvg, clarityAvg, sentimentAvg, startedAt, endedAtIso,
                globalAssessment, topStrengths, priorityImprovements, recommendedResources, readinessLevel);
    }

    public InterviewSession withSummary(SessionSummary s) {
        return new InterviewSession(id, userId, type, position, difficulty, status, questionCount,
                overallScore, relevanceAvg, clarityAvg, sentimentAvg, startedAt, endedAt,
                s.globalAssessment(), s.topStrengths(), s.priorityImprovements(), s.recommendedResources(),
                s.readinessLevel());
    }

    /** Synthèse reconstruite à partir de la session déjà terminée (réponse idempotente). */
    public SessionSummary storedSummary() {
        return new SessionSummary(overallScore * 10, globalAssessment, topStrengths, priorityImprovements,
                recommendedResources, readinessLevel);
    }
}
