package com.pfa.interviewai.domain.exception;

public class SessionNotInProgressException extends DomainException {

    public SessionNotInProgressException(String sessionId) {
        super("Session is not in progress: " + sessionId);
    }
}
