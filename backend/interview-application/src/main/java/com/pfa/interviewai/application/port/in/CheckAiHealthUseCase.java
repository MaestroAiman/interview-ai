package com.pfa.interviewai.application.port.in;

import com.pfa.interviewai.domain.model.ai.AiProviderName;

public interface CheckAiHealthUseCase {

    AiHealth check(AiProviderName provider);

    record AiHealth(String provider, String status, String message, long latencyMs, String model, String url) {

        public boolean reachable() {
            return "ok".equals(status);
        }
    }
}
