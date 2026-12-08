package com.pfa.interviewai.application.service;

import com.pfa.interviewai.application.port.in.StartAdaptiveSessionUseCase.StartSessionCommand;
import com.pfa.interviewai.application.port.in.StartAdaptiveSessionUseCase.StartedSession;
import com.pfa.interviewai.application.port.in.SubmitAdaptiveAnswerUseCase.AnswerOutcome;
import com.pfa.interviewai.application.port.in.SubmitAdaptiveAnswerUseCase.SubmitAnswerCommand;
import com.pfa.interviewai.domain.exception.AiUnavailableException;
import com.pfa.interviewai.domain.exception.QuestionNotFoundException;
import com.pfa.interviewai.domain.exception.SessionAccessDeniedException;
import com.pfa.interviewai.domain.exception.SessionNotFoundException;
import com.pfa.interviewai.domain.exception.SessionNotInProgressException;
import com.pfa.interviewai.domain.model.ai.AdaptiveLevel;
import com.pfa.interviewai.domain.model.ai.AiProviderName;
import com.pfa.interviewai.domain.model.question.Question;
import com.pfa.interviewai.domain.model.session.Difficulty;
import com.pfa.interviewai.domain.model.session.InterviewSession;
import com.pfa.interviewai.domain.model.session.InterviewType;
import com.pfa.interviewai.domain.model.session.SessionStatus;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AdaptiveSessionServiceTest {

    private final InMemory.Sessions sessions = new InMemory.Sessions();
    private final InMemory.Questions questions = new InMemory.Questions();
    private final InMemory.Answers answers = new InMemory.Answers();
    private final InMemory.Feedbacks feedbacks = new InMemory.Feedbacks();
    private final FakeAi.Registry ai = new FakeAi.Registry();
    private final Clock clock = Clock.fixed(Instant.parse("2026-03-10T12:00:00Z"), ZoneOffset.UTC);
    private final AdaptiveSessionService service = new AdaptiveSessionService(sessions, questions, answers,
            feedbacks, ai, new InMemory.Ids(), clock, Runnable::run);

    private StartedSession start(int count) {
        return service.start(new StartSessionCommand("u1", InterviewType.TECHNICAL, "Dev", Difficulty.MID, count,
                null));
    }

    private AnswerOutcome answer(String sessionId, Question q) {
        return service.submit(new SubmitAnswerCommand("u1", sessionId, q.id(), "my answer", null));
    }

    @Test
    void startCreatesSessionAndIntermediateFirstQuestion() {
        var started = start(3);
        InterviewSession s = sessions.byId.get(started.sessionId());
        assertThat(s.status()).isEqualTo(SessionStatus.IN_PROGRESS);
        assertThat(s.startedAt()).isEqualTo("2026-03-10T12:00:00Z");
        assertThat(started.firstQuestion().order()).isEqualTo(1);
        assertThat(started.firstQuestion().sessionId()).isEqualTo(started.sessionId());
        assertThat(ai.ollama().requestedLevels).containsExactly(AdaptiveLevel.INTERMEDIATE);
    }

    @Test
    void requestedProviderIsUsedForTheWholeRequest() {
        service.start(new StartSessionCommand("u1", InterviewType.HR, "Dev", Difficulty.MID, 2,
                AiProviderName.CLAUDE));
        assertThat(ai.claude().calls).containsExactly("generateAdaptiveQuestion");
        assertThat(ai.ollama().calls).isEmpty();
    }

    @Test
    void answerSavesFeedbackAndNextQuestionWithAdaptedLevel() {
        var started = start(3);
        AnswerOutcome out = answer(started.sessionId(), started.firstQuestion());

        assertThat(out.summary()).isNull();
        assertThat(out.nextQuestion().order()).isEqualTo(2);
        assertThat(out.feedback().globalScore()).isEqualTo(80f);
        assertThat(out.feedback().sentimentScore()).isZero();
        assertThat(out.feedback().strengths()).isEqualTo("pos");
        assertThat(answers.all).hasSize(1);
        assertThat(feedbacks.all).hasSize(1);
        // Aucun feedback avant cette réponse : moyenne 50, donc intermediate.
        assertThat(ai.ollama().requestedLevels).containsExactly(AdaptiveLevel.INTERMEDIATE,
                AdaptiveLevel.INTERMEDIATE);

        answer(started.sessionId(), out.nextQuestion());
        assertThat(ai.ollama().requestedLevels).last().isEqualTo(AdaptiveLevel.ADVANCED);
    }

    @Test
    void lastAnswerCompletesSessionWithSummary() {
        var started = start(1);
        AnswerOutcome out = answer(started.sessionId(), started.firstQuestion());

        assertThat(out.nextQuestion()).isNull();
        assertThat(out.summary().overallScore()).isEqualTo(80f);
        InterviewSession s = sessions.byId.get(started.sessionId());
        assertThat(s.status()).isEqualTo(SessionStatus.COMPLETED);
        assertThat(s.overallScore()).isEqualTo(8f);
        assertThat(s.relevanceAvg()).isEqualTo(8f);
        assertThat(s.globalAssessment()).isEqualTo("Good");
        assertThat(s.endedAt()).isEqualTo("2026-03-10T12:00:00Z");
        assertThat(ai.ollama().lastPairs).singleElement()
                .satisfies(p -> assertThat(p.answer()).isEqualTo("my answer"));
        assertThat(ai.ollama().calls).filteredOn("generateAdaptiveQuestion"::equals).hasSize(1);
    }

    @Test
    void resubmittingAnAnsweredQuestionReplaysWithoutCallingAi() {
        var started = start(3);
        AnswerOutcome first = answer(started.sessionId(), started.firstQuestion());
        int callsBefore = ai.ollama().calls.size();

        AnswerOutcome again = answer(started.sessionId(), started.firstQuestion());

        assertThat(ai.ollama().calls).hasSize(callsBefore);
        assertThat(again.feedback()).isEqualTo(first.feedback());
        assertThat(again.nextQuestion()).isEqualTo(first.nextQuestion());
        assertThat(feedbacks.all).hasSize(1);
    }

    @Test
    void replayOfLastQuestionReturnsStoredSummary() {
        var started = start(1);
        answer(started.sessionId(), started.firstQuestion());
        AnswerOutcome again = answer(started.sessionId(), started.firstQuestion());
        assertThat(again.nextQuestion()).isNull();
        assertThat(again.summary().overallScore()).isEqualTo(80f);
        assertThat(again.summary().readinessLevel()).isEqualTo("ready");
    }

    @Test
    void rejectsOtherUsersUnknownSessionsAndQuestions() {
        var started = start(2);
        assertThatThrownBy(() -> service.submit(new SubmitAnswerCommand("intruder", started.sessionId(),
                started.firstQuestion().id(), "x", null)))
                .isInstanceOf(SessionAccessDeniedException.class)
                .hasMessage("Access denied to session: " + started.sessionId());
        assertThatThrownBy(() -> service.submit(new SubmitAnswerCommand("u1", "nope", "q", "x", null)))
                .isInstanceOf(SessionNotFoundException.class)
                .hasMessage("Session not found: nope");
        assertThatThrownBy(() -> service.submit(new SubmitAnswerCommand("u1", started.sessionId(), "missing", "x",
                null)))
                .isInstanceOf(QuestionNotFoundException.class)
                .hasMessage("Question not found: missing");
    }

    @Test
    void endSessionComputesSummaryAndRefusesASecondEnd() {
        var started = start(5);
        answer(started.sessionId(), started.firstQuestion());
        var summary = service.end("u1", started.sessionId(), null);
        assertThat(summary.overallScore()).isEqualTo(80f);
        assertThat(ai.ollama().lastPairs).hasSize(2);
        assertThat(ai.ollama().lastPairs.get(1).answer()).isEqualTo("(no answer)");

        assertThatThrownBy(() -> service.end("u1", started.sessionId(), null))
                .isInstanceOf(SessionNotInProgressException.class)
                .hasMessage("Session is not in progress: " + started.sessionId());
    }

    @Test
    void aiFailureInParallelTaskIsUnwrapped() {
        var started = start(2);
        ai.ollama().failure = new AiUnavailableException("Ollama server is unreachable");
        assertThatThrownBy(() -> answer(started.sessionId(), started.firstQuestion()))
                .isInstanceOf(AiUnavailableException.class);
    }

    @Test
    void stateIsReservedToOwner() {
        var started = start(2);
        assertThat(service.getState("u1", started.sessionId()).questions()).hasSize(1);
        assertThatThrownBy(() -> service.getState("u2", started.sessionId()))
                .isInstanceOf(SessionAccessDeniedException.class);
    }
}
