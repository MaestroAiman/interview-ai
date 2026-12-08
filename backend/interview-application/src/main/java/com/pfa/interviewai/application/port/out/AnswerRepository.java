package com.pfa.interviewai.application.port.out;

import com.pfa.interviewai.domain.model.answer.Answer;

import java.util.List;

public interface AnswerRepository {

    void save(Answer answer);

    List<Answer> findBySession(String sessionId);

    void deleteBySession(String sessionId);
}
