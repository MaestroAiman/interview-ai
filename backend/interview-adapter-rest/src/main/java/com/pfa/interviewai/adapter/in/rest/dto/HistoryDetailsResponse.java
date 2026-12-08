package com.pfa.interviewai.adapter.in.rest.dto;

import java.util.List;

public record HistoryDetailsResponse(
        InterviewSessionJson session,
        List<QuestionJson> questions,
        List<AnswerJson> answers,
        List<FeedbackJson> feedbacks) {
}
