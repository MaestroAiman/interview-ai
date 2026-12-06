package com.pfa.interviewai.adapter.in.rest.dto;

/** Réponse du parcours adaptatif : question suivante ou synthèse (les deux null sont possibles). */
public record AnswerFeedbackResponse(FeedbackJson feedback, QuestionJson nextQuestion,
                                     SessionSummaryJson sessionSummary) {
}
