package com.pfa.interviewai.domain;

import com.pfa.interviewai.domain.model.feedback.Feedback;
import com.pfa.interviewai.domain.model.session.Difficulty;
import com.pfa.interviewai.domain.model.session.InterviewSession;
import com.pfa.interviewai.domain.model.session.InterviewType;
import com.pfa.interviewai.domain.model.session.SessionStatus;

import java.util.List;

public final class Fixtures {

    private Fixtures() {
    }

    public static InterviewSession session(String id, InterviewType type, SessionStatus status, float score,
                                           String startedAt) {
        return new InterviewSession(id, "u1", type, "Dev", Difficulty.MID, status, 5, score, 0, 0, 0,
                startedAt, null, null, List.of(), List.of(), List.of(), null);
    }

    public static Feedback feedback(float overall, float relevance, float clarity, float sentiment, float global) {
        return new Feedback("f", "s", "q", "a", relevance, clarity, sentiment, overall, null, null, null, null,
                0, 0, 0, global, null, List.of(), List.of(), null, null, null, null, null);
    }
}
