package com.pfa.interviewai.application.port.out;

import com.pfa.interviewai.domain.model.question.Question;

import java.util.List;

public interface QuestionRepository {

    void save(Question question);

    /** Questions de la session, triées par order croissant. */
    List<Question> findAllBySession(String sessionId);
}
