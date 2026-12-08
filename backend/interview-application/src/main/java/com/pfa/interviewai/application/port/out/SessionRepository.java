package com.pfa.interviewai.application.port.out;

import com.pfa.interviewai.domain.model.session.InterviewSession;

import java.util.List;
import java.util.Optional;

public interface SessionRepository {

    void save(InterviewSession session);

    void update(InterviewSession session);

    Optional<InterviewSession> findById(String id);

    /** Sessions de l'utilisateur, triées par startedAt décroissant. */
    List<InterviewSession> findByUserId(String userId);

    /** Toutes les sessions, triées par startedAt décroissant. */
    List<InterviewSession> findAll();

    /** Supprime la session et sa sous-collection de questions. */
    void delete(String id);
}
