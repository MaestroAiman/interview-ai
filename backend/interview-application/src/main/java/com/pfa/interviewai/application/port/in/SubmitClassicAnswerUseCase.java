package com.pfa.interviewai.application.port.in;

import com.pfa.interviewai.domain.model.ai.AiProviderName;
import com.pfa.interviewai.domain.model.feedback.Feedback;
import com.pfa.interviewai.domain.model.question.Question;

public interface SubmitClassicAnswerUseCase {

    ClassicAnswerOutcome submit(ClassicAnswerCommand command);

    record ClassicAnswerCommand(String userId, String sessionId, String questionId, String answerText,
                                AiProviderName provider) {
    }

    /** nextQuestion est null quand la session vient d'être terminée. */
    record ClassicAnswerOutcome(Feedback feedback, Question nextQuestion) {
    }
}
