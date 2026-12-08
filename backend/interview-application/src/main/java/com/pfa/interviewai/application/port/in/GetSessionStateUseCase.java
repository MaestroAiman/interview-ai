package com.pfa.interviewai.application.port.in;

public interface GetSessionStateUseCase {

    SessionDetailsView getState(String userId, String sessionId);
}
