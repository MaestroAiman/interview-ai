package com.pfa.interviewai.domain.exception;

/** Le fournisseur d'IA n'a pas pu répondre (réseau, quota, délai) : traduit en 503. */
public class AiUnavailableException extends DomainException {

    public AiUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }

    public AiUnavailableException(String message) {
        super(message);
    }
}
