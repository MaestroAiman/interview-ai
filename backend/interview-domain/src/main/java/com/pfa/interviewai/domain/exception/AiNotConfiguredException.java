package com.pfa.interviewai.domain.exception;

/** Le fournisseur d'IA demandé n'est pas configuré (ex. : ANTHROPIC_API_KEY absente). */
public class AiNotConfiguredException extends DomainException {

    public AiNotConfiguredException(String message) {
        super(message);
    }
}
