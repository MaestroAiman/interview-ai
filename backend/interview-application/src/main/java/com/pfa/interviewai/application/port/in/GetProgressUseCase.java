package com.pfa.interviewai.application.port.in;

import com.pfa.interviewai.domain.policy.ProgressSeries;

public interface GetProgressUseCase {

    ProgressSeries getProgress(String userId);
}
