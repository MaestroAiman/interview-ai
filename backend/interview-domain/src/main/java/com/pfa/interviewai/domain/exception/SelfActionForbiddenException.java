package com.pfa.interviewai.domain.exception;

public class SelfActionForbiddenException extends DomainException {

    private SelfActionForbiddenException(String message) {
        super(message);
    }

    public static SelfActionForbiddenException delete() {
        return new SelfActionForbiddenException("Cannot delete yourself");
    }

    public static SelfActionForbiddenException demote() {
        return new SelfActionForbiddenException("Cannot demote yourself");
    }
}
