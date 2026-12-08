package com.pfa.interviewai.adapter.in.rest.dto;

import java.util.List;

/** totalQuestions = session.questionCount ; answeredCount = nombre de feedbacks. */
public record SessionStateResponse(
        InterviewSessionJson session,
        List<QuestionJson> questions,
        List<AnswerJson> answers,
        List<FeedbackJson> feedbacks,
        int totalQuestions,
        int answeredCount) {
}
