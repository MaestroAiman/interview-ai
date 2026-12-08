package com.pfa.interviewai.application.port.in;

import com.pfa.interviewai.domain.model.ai.AiProviderName;
import com.pfa.interviewai.domain.model.feedback.Feedback;
import com.pfa.interviewai.domain.model.question.Question;
import com.pfa.interviewai.domain.model.session.SessionSummary;

public interface SubmitAdaptiveAnswerUseCase {

    AnswerOutcome submit(SubmitAnswerCommand command);

    record SubmitAnswerCommand(String userId, String sessionId, String questionId, String answerText,
                               AiProviderName provider) {
    }

    /** nextQuestion et summary sont mutuellement exclusifs ; les deux sont null sur la dernière question rejouée. */
    record AnswerOutcome(Feedback feedback, Question nextQuestion, SessionSummary summary) {
    }
}
