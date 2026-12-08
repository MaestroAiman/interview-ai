package com.pfa.interviewai.application.port.out;

import com.pfa.interviewai.domain.model.feedback.Feedback;

import java.util.List;

public interface FeedbackRepository {

    void save(Feedback feedback);

    List<Feedback> findBySession(String sessionId);

    void deleteBySession(String sessionId);
}
