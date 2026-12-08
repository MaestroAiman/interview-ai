package com.pfa.interviewai.application.service;

import com.pfa.interviewai.application.port.in.SubmitClassicAnswerUseCase;
import com.pfa.interviewai.application.port.out.AiProviderRegistry;
import com.pfa.interviewai.application.port.out.FeedbackRepository;
import com.pfa.interviewai.application.port.out.IdGenerator;
import com.pfa.interviewai.application.port.out.QuestionRepository;
import com.pfa.interviewai.application.port.out.SessionRepository;
import com.pfa.interviewai.domain.exception.QuestionNotFoundException;
import com.pfa.interviewai.domain.model.ai.ClassicEvaluation;
import com.pfa.interviewai.domain.model.feedback.Feedback;
import com.pfa.interviewai.domain.model.question.Question;
import com.pfa.interviewai.domain.model.session.InterviewSession;
import com.pfa.interviewai.domain.policy.SessionScoring;

import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Parcours classique (endpoint 10). Différence voulue avec le legacy : la propriété
 * de la session est vérifiée (anomalie A1).
 */
public class ClassicSessionService implements SubmitClassicAnswerUseCase {

    private final SessionRepository sessions;
    private final QuestionRepository questions;
    private final FeedbackRepository feedbacks;
    private final AiProviderRegistry ai;
    private final IdGenerator ids;
    private final Clock clock;
    private final SessionLoader loader;

    public ClassicSessionService(SessionRepository sessions, QuestionRepository questions,
                                 FeedbackRepository feedbacks, AiProviderRegistry ai, IdGenerator ids, Clock clock) {
        this.sessions = sessions;
        this.questions = questions;
        this.feedbacks = feedbacks;
        this.ai = ai;
        this.ids = ids;
        this.clock = clock;
        this.loader = new SessionLoader(sessions);
    }

    @Override
    public ClassicAnswerOutcome submit(ClassicAnswerCommand c) {
        InterviewSession session = loader.loadOwned(c.sessionId(), c.userId());
        List<Question> sessionQuestions = questions.findAllBySession(c.sessionId());
        Question current = sessionQuestions.stream()
                .filter(q -> Objects.equals(q.id(), c.questionId()))
                .findFirst()
                .orElseThrow(QuestionNotFoundException::new);

        ClassicEvaluation evaluation = ai.resolve(c.provider()).evaluateAnswer(current.content(), c.answerText(),
                session.position(), session.type().name());
        Feedback feedback = Feedback.fromClassic(ids.newId(), c.sessionId(), c.questionId(), c.answerText(),
                evaluation);
        feedbacks.save(feedback);

        Question next = sessionQuestions.stream()
                .filter(q -> q.order() > current.order())
                .min(Comparator.comparingInt(Question::order))
                .orElse(null);
        if (next == null) {
            complete(c.sessionId());
        }
        return new ClassicAnswerOutcome(feedback, next);
    }

    private void complete(String sessionId) {
        InterviewSession session = loader.load(sessionId);
        InterviewSession updated = SessionScoring.averages(feedbacks.findBySession(sessionId))
                .map(session::withClassicAverages)
                .orElse(session)
                .completed(Instant.now(clock).toString());
        sessions.update(updated);
    }
}
