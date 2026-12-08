package com.pfa.interviewai.domain.exception;

/** L'IA a répondu mais sa réponse est inexploitable : traduit en 502. */
public class CvRecommendationUnavailableException extends DomainException {

    public CvRecommendationUnavailableException(Throwable cause) {
        super("CV analysis could not produce a recommendation", cause);
    }
}
