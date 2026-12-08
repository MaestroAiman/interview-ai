package com.pfa.interviewai.domain.exception;

public class PasswordsDoNotMatchException extends DomainException {

    public PasswordsDoNotMatchException() {
        super("Passwords do not match");
    }
}
