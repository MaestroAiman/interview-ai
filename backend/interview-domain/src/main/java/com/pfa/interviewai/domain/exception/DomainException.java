package com.pfa.interviewai.domain.exception;

/** Racine des erreurs métier ; l'adaptateur REST les traduit en statut HTTP. */
public abstract class DomainException extends RuntimeException {

    protected DomainException(String message) {
        super(message);
    }

    protected DomainException(String message, Throwable cause) {
        super(message, cause);
    }
}
