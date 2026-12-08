package com.pfa.interviewai.application.service;

import com.pfa.interviewai.application.port.in.EndSessionUseCase;
import com.pfa.interviewai.application.port.in.GetSessionStateUseCase;
import com.pfa.interviewai.application.port.in.SessionDetailsView;
import com.pfa.interviewai.application.port.in.StartAdaptiveSessionUseCase;
import com.pfa.interviewai.application.port.in.SubmitAdaptiveAnswerUseCase;
import com.pfa.interviewai.application.port.out.AiProvider;
import com.pfa.interviewai.application.port.out.AiProviderRegistry;
import com.pfa.interviewai.application.port.out.AnswerRepository;
import com.pfa.interviewai.application.port.out.FeedbackRepository;
import com.pfa.interviewai.application.port.out.IdGenerator;
import com.pfa.interviewai.application.port.out.QuestionRepository;
import com.pfa.interviewai.application.port.out.SessionRepository;
import com.pfa.interviewai.domain.exception.QuestionNotFoundException;
import com.pfa.interviewai.domain.exception.SessionNotInProgressException;
import com.pfa.interviewai.domain.model.ai.AdaptiveLevel;
import com.pfa.interviewai.domain.model.ai.AiProviderName;
import com.pfa.interviewai.domain.model.ai.AnswerAnalysis;
import com.pfa.interviewai.domain.model.ai.FeedbackNarrative;
import com.pfa.interviewai.domain.model.ai.QaPair;
import com.pfa.interviewai.domain.model.answer.Answer;
import com.pfa.interviewai.domain.model.feedback.Feedback;
import com.pfa.interviewai.domain.model.question.GeneratedQuestion;
import com.pfa.interviewai.domain.model.question.Question;
import com.pfa.interviewai.domain.model.session.InterviewSession;
import com.pfa.interviewai.domain.model.session.SessionSummary;
import com.pfa.interviewai.domain.policy.AdaptiveDifficultyPolicy;
import com.pfa.interviewai.domain.policy.ScoreAverages;
import com.pfa.interviewai.domain.policy.SessionScoring;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;

/** Parcours adaptatif : démarrage, réponses, état et fin anticipée (endpoints 6 à 9). */
public class AdaptiveSessionService implements StartAdaptiveSessionUseCase, SubmitAdaptiveAnswerUseCase,
        GetSessionStateUseCase, EndSessionUseCase {

    private final SessionRepository sessions;
    private final QuestionRepository questions;
    private final AnswerRepository answers;
    private final FeedbackRepository feedbacks;
    private final AiProviderRegistry ai;
    private final IdGenerator ids;
    private final Clock clock;
    private final Executor aiExecutor;
    private final SessionLoader loader;

    public AdaptiveSessionService(SessionRepository sessions, QuestionRepository questions, AnswerRepository answers,
                                  FeedbackRepository feedbacks, AiProviderRegistry ai, IdGenerator ids, Clock clock,
                                  Executor aiExecutor) {
        this.sessions = sessions;
        this.questions = questions;
        this.answers = answers;
        this.feedbacks = feedbacks;
        this.ai = ai;
        this.ids = ids;
        this.clock = clock;
        this.aiExecutor = aiExecutor;
        this.loader = new SessionLoader(sessions);
    }

    @Override
    public StartedSession start(StartSessionCommand c) {
        AiProvider provider = ai.resolve(c.provider());
        InterviewSession session = InterviewSession.start(ids.newId(), c.userId(), c.type(), c.position(),
                c.difficulty(), c.questionCount(), now());
        sessions.save(session);
        GeneratedQuestion generated = provider.generateAdaptiveQuestion(c.type().name(), c.position(),
                AdaptiveLevel.INTERMEDIATE, List.of());
        Question first = Question.from(ids.newId(), session.id(), 1, generated);
        questions.save(first);
        return new StartedSession(session.id(), first);
    }

    @Override
    public AnswerOutcome submit(SubmitAnswerCommand c) {
        InterviewSession session = loader.loadOwned(c.sessionId(), c.userId());
        List<Question> sessionQuestions = questions.findAllBySession(c.sessionId());
        List<Feedback> previous = feedbacks.findBySession(c.sessionId());

        Optional<Feedback> existing = previous.stream()
                .filter(f -> c.questionId().equals(f.questionId()))
                .findFirst();
        if (existing.isPresent()) {
            return replay(session, sessionQuestions, c.questionId(), existing.get());
        }

        if (!session.isInProgress()) {
            throw new SessionNotInProgressException(c.sessionId());
        }
        Question current = findQuestion(sessionQuestions, c.questionId());
        answers.save(new Answer(ids.newId(), c.sessionId(), c.questionId(), c.answerText(), now()));

        AiProvider provider = ai.resolve(c.provider());
        AnswerAnalysis analysis = provider.analyzeAnswer(current.content(), current.category(), c.answerText());
        AdaptiveLevel nextLevel = AdaptiveDifficultyPolicy.nextLevel(previous);
        boolean isLast = current.order() >= session.questionCount();
        List<String> asked = sessionQuestions.stream().map(Question::describeForPrompt).toList();

        CompletableFuture<FeedbackNarrative> narrativeFuture = CompletableFuture.supplyAsync(() ->
                provider.writeFeedback(current.content(), c.answerText(), current.category(), analysis), aiExecutor);
        CompletableFuture<GeneratedQuestion> nextFuture = isLast
                ? CompletableFuture.completedFuture(null)
                : CompletableFuture.supplyAsync(() -> provider.generateAdaptiveQuestion(session.type().name(),
                        session.position(), nextLevel, asked), aiExecutor);

        Feedback feedback = Feedback.fromAdaptive(ids.newId(), c.sessionId(), c.questionId(), c.answerText(),
                analysis, join(narrativeFuture));
        feedbacks.save(feedback);

        if (isLast) {
            SessionSummary summary = endWithSummary(session, feedbacks.findBySession(c.sessionId()),
                    sessionQuestions, provider);
            return new AnswerOutcome(feedback, null, summary);
        }
        Question next = Question.from(ids.newId(), c.sessionId(), current.order() + 1, join(nextFuture));
        questions.save(next);
        return new AnswerOutcome(feedback, next, null);
    }

    @Override
    public SessionDetailsView getState(String userId, String sessionId) {
        InterviewSession session = loader.loadOwned(sessionId, userId);
        return new SessionDetailsView(session, questions.findAllBySession(sessionId),
                answers.findBySession(sessionId), feedbacks.findBySession(sessionId));
    }

    @Override
    public SessionSummary end(String userId, String sessionId, AiProviderName p) {
        InterviewSession session = loader.loadOwned(sessionId, userId);
        if (!session.isInProgress()) {
            throw new SessionNotInProgressException(sessionId);
        }
        return endWithSummary(session, feedbacks.findBySession(sessionId), questions.findAllBySession(sessionId),
                ai.resolve(p));
    }

    /** Réponse déjà évaluée (double envoi) : on renvoie le résultat existant sans rappeler l'IA. */
    private AnswerOutcome replay(InterviewSession session, List<Question> sessionQuestions, String questionId,
                                 Feedback existing) {
        Question current = findQuestion(sessionQuestions, questionId);
        if (current.order() >= session.questionCount() || session.isCompleted()) {
            return new AnswerOutcome(existing, null, session.storedSummary());
        }
        Question next = sessionQuestions.stream()
                .filter(q -> q.order() == current.order() + 1)
                .findFirst()
                .orElse(null);
        return new AnswerOutcome(existing, next, null);
    }

    private SessionSummary endWithSummary(InterviewSession session, List<Feedback> sessionFeedbacks,
                                          List<Question> sessionQuestions, AiProvider provider) {
        List<Answer> sessionAnswers = answers.findBySession(session.id());
        List<QaPair> pairs = new ArrayList<>();
        for (Question q : sessionQuestions) {
            String answer = sessionAnswers.stream()
                    .filter(a -> Objects.equals(a.questionId(), q.id()))
                    .map(Answer::text)
                    .findFirst()
                    .orElse(QaPair.NO_ANSWER);
            float score = sessionFeedbacks.stream()
                    .filter(f -> Objects.equals(f.questionId(), q.id()))
                    .map(Feedback::globalScore)
                    .findFirst()
                    .orElse(0f);
            pairs.add(new QaPair(q.content(), answer, score));
        }
        SessionSummary summary = provider.summarizeSession(pairs);

        InterviewSession updated = session;
        Optional<ScoreAverages> averages = SessionScoring.averages(sessionFeedbacks);
        if (averages.isPresent()) {
            updated = updated.withAdaptiveAverages(averages.get());
        }
        updated = updated.completed(now()).withSummary(summary);
        sessions.update(updated);
        return summary.withOverallScore(updated.overallScore() * 10);
    }

    private static Question findQuestion(List<Question> sessionQuestions, String questionId) {
        return sessionQuestions.stream()
                .filter(q -> Objects.equals(q.id(), questionId))
                .findFirst()
                .orElseThrow(() -> new QuestionNotFoundException(questionId));
    }

    /** Déballe l'exception d'une tâche parallèle pour que l'adaptateur REST la traduise. */
    private static <T> T join(CompletableFuture<T> future) {
        try {
            return future.join();
        } catch (CompletionException e) {
            if (e.getCause() instanceof RuntimeException runtime) {
                throw runtime;
            }
            throw e;
        }
    }

    private String now() {
        return Instant.now(clock).toString();
    }
}
