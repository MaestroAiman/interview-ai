package com.pfa.interviewai.domain.model.ai;

/** Entrée de la synthèse de session : globalScore sur 100, réponse « (no answer) » si absente. */
public record QaPair(String question, String answer, float globalScore) {

    public static final String NO_ANSWER = "(no answer)";
}
