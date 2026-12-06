package com.pfa.interviewai.application.port.in;

import com.pfa.interviewai.domain.model.ai.AiProviderName;
import com.pfa.interviewai.domain.model.question.Question;
import com.pfa.interviewai.domain.model.session.Difficulty;
import com.pfa.interviewai.domain.model.session.InterviewType;

public interface StartAdaptiveSessionUseCase {

    StartedSession start(StartSessionCommand command);

    /** @param provider fournisseur demandé, null pour celui de la configuration */
    record StartSessionCommand(String userId, InterviewType type, String position, Difficulty difficulty,
                               int questionCount, AiProviderName provider) {
    }

    record StartedSession(String sessionId, Question firstQuestion) {
    }
}
