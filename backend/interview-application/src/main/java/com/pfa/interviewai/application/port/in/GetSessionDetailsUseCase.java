package com.pfa.interviewai.application.port.in;

public interface GetSessionDetailsUseCase {

    /** Un administrateur voit toutes les sessions ; un utilisateur seulement les siennes. */
    SessionDetailsView getDetails(Requester requester, String sessionId);

    record Requester(String userId, boolean admin) {
    }
}
