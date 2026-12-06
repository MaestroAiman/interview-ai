package com.pfa.interviewai.application.port.in;

import com.pfa.interviewai.domain.model.ai.AiProviderName;
import com.pfa.interviewai.domain.model.session.SessionSummary;

public interface EndSessionUseCase {

    SessionSummary end(String userId, String sessionId, AiProviderName provider);
}
