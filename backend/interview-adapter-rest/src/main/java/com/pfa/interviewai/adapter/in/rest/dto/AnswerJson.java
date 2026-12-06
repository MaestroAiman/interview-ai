package com.pfa.interviewai.adapter.in.rest.dto;

/** Réponse enregistrée. Le champ s'appelle {@code text} (Android lit answerText : A4, backlog). */
public record AnswerJson(String id, String sessionId, String questionId, String text, String submittedAt) {
}
