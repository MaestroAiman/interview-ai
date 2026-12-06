package com.pfa.interviewai.adapter.in.rest;

import com.pfa.interviewai.domain.model.answer.Answer;
import com.pfa.interviewai.domain.model.feedback.Feedback;
import com.pfa.interviewai.domain.model.question.Question;
import com.pfa.interviewai.domain.model.session.Difficulty;
import com.pfa.interviewai.domain.model.session.InterviewSession;
import com.pfa.interviewai.domain.model.session.InterviewType;
import com.pfa.interviewai.domain.model.session.SessionStatus;
import com.pfa.interviewai.domain.model.session.SessionSummary;

import java.util.List;

/** Objets du domaine aux valeurs fixes, pour comparer le JSON produit au contrat du §4.2. */
public final class Fixtures {

    private Fixtures() {
    }

    public static Question question() {
        return new Question("q-1", "s-1", "Explain CAP.", 1, "System Design", "intermediate", 120,
                List.of("consistency", "availability"));
    }

    public static Feedback feedback() {
        return new Feedback("f-1", "s-1", "q-1", "My answer", 7.5f, 6f, 0f, 7f,
                "Good", "More depth", "Example", "Keep going",
                70f, 65f, 60f, 70f, "mid", List.of("clarity"), List.of("examples"),
                "Good", "More depth", "Use STAR", "Example", "same");
    }

    public static Answer answer() {
        return new Answer("a-1", "s-1", "q-1", "My answer", "2026-12-06T10:15:30.123Z");
    }

    public static InterviewSession session() {
        return new InterviewSession("s-1", "u-1", InterviewType.TECHNICAL, "Backend", Difficulty.MID,
                SessionStatus.IN_PROGRESS, 10, 0f, 0f, 0f, 0f, "2026-12-06T10:00:00Z", null, null,
                List.of(), List.of(), List.of(), null);
    }

    public static SessionSummary summary() {
        return new SessionSummary(72f, "Solid", List.of("clarity"), List.of("depth"), List.of("book"),
                "almost_ready");
    }
}
