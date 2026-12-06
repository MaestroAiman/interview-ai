package com.pfa.interviewai.domain.model.cv;

/** Recommandation d'entretien déduite d'un CV (type, poste, difficulté, justification). */
public record CvRecommendation(String type, String position, String difficulty, String reasoning) {
}
