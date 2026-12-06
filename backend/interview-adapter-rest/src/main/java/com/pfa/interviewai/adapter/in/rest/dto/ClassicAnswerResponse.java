package com.pfa.interviewai.adapter.in.rest.dto;

/** Réponse du parcours classique (POST /session/answer). */
public record ClassicAnswerResponse(FeedbackJson feedback, QuestionJson nextQuestion) {
}
