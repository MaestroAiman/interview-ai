package com.pfa.interviewai.application.service;

import com.pfa.interviewai.application.port.out.SessionRepository;
import com.pfa.interviewai.domain.exception.SessionAccessDeniedException;
import com.pfa.interviewai.domain.exception.SessionNotFoundException;
import com.pfa.interviewai.domain.model.session.InterviewSession;

/** Chargement d'une session avec contrôle de propriété, partagé par les services. */
final class SessionLoader {

    private final SessionRepository sessions;

    SessionLoader(SessionRepository sessions) {
        this.sessions = sessions;
    }

    InterviewSession load(String sessionId) {
        return sessions.findById(sessionId).orElseThrow(() -> new SessionNotFoundException(sessionId));
    }

    InterviewSession loadOwned(String sessionId, String userId) {
        InterviewSession session = load(sessionId);
        if (!session.isOwnedBy(userId)) {
            throw new SessionAccessDeniedException(sessionId);
        }
        return session;
    }
}
