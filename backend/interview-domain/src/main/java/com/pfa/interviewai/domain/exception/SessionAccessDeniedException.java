package com.pfa.interviewai.domain.exception;

public class SessionAccessDeniedException extends DomainException {

    public SessionAccessDeniedException(String sessionId) {
        super("Access denied to session: " + sessionId);
    }
}
