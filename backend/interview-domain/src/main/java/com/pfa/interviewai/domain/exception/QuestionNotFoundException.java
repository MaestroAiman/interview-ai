package com.pfa.interviewai.domain.exception;

public class QuestionNotFoundException extends DomainException {

    /** Message du mode adaptatif : « Question not found: id ». */
    public QuestionNotFoundException(String questionId) {
        super("Question not found: " + questionId);
    }

    /** Message du parcours classique : « Question not found ». */
    public QuestionNotFoundException() {
        super("Question not found");
    }
}
