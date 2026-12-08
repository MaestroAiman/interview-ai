package com.pfa.interviewai.domain.model;

import com.pfa.interviewai.domain.exception.AiNotConfiguredException;
import com.pfa.interviewai.domain.exception.AiUnavailableException;
import com.pfa.interviewai.domain.exception.CvRecommendationUnavailableException;
import com.pfa.interviewai.domain.exception.EmailAlreadyRegisteredException;
import com.pfa.interviewai.domain.exception.InvalidCredentialsException;
import com.pfa.interviewai.domain.exception.InvalidCvException;
import com.pfa.interviewai.domain.exception.PasswordsDoNotMatchException;
import com.pfa.interviewai.domain.exception.QuestionNotFoundException;
import com.pfa.interviewai.domain.exception.SelfActionForbiddenException;
import com.pfa.interviewai.domain.exception.SessionAccessDeniedException;
import com.pfa.interviewai.domain.exception.SessionNotFoundException;
import com.pfa.interviewai.domain.exception.SessionNotInProgressException;
import com.pfa.interviewai.domain.exception.UserNotFoundException;
import com.pfa.interviewai.domain.model.ai.AdaptiveLevel;
import com.pfa.interviewai.domain.model.ai.AnswerAnalysis;
import com.pfa.interviewai.domain.model.ai.ClassicEvaluation;
import com.pfa.interviewai.domain.model.ai.FeedbackNarrative;
import com.pfa.interviewai.domain.model.feedback.Feedback;
import com.pfa.interviewai.domain.model.question.GeneratedQuestion;
import com.pfa.interviewai.domain.model.question.Question;
import com.pfa.interviewai.domain.model.session.Difficulty;
import com.pfa.interviewai.domain.model.session.InterviewSession;
import com.pfa.interviewai.domain.model.session.InterviewType;
import com.pfa.interviewai.domain.model.session.SessionStatus;
import com.pfa.interviewai.domain.model.session.SessionSummary;
import com.pfa.interviewai.domain.model.user.Role;
import com.pfa.interviewai.domain.model.user.User;
import com.pfa.interviewai.domain.policy.ScoreAverages;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ModelTest {

    @Test
    void enumsKeepLegacyLabels() {
        assertThat(InterviewType.HR.label()).isEqualTo("Human Resources");
        assertThat(InterviewType.TECHNICAL.icon()).isEqualTo("💻");
        assertThat(Difficulty.MID.label()).isEqualTo("Mid-level");
        assertThat(Difficulty.SENIOR.description()).isEqualTo("Senior position, 5+ years experience");
        assertThat(AdaptiveLevel.BEGINNER.promptValue()).isEqualTo("beginner");
    }

    @Test
    void sessionLifecycle() {
        InterviewSession s = InterviewSession.start("s1", "u1", InterviewType.HR, "Dev", Difficulty.JUNIOR, 3,
                "2026-01-01T00:00:00Z");
        assertThat(s.isInProgress()).isTrue();
        assertThat(s.isOwnedBy("u1")).isTrue();
        assertThat(s.isOwnedBy("u2")).isFalse();

        InterviewSession classic = s.withClassicAverages(new ScoreAverages(7, 6, 5, 4));
        assertThat(classic.sentimentAvg()).isEqualTo(4f);
        InterviewSession adaptive = classic.withAdaptiveAverages(new ScoreAverages(8, 8, 8, 1));
        assertThat(adaptive.sentimentAvg()).as("inchangé en adaptatif").isEqualTo(4f);
        assertThat(adaptive.overallScore()).isEqualTo(8f);

        var summary = new SessionSummary(55, "Good", List.of("a"), List.of("b"), List.of("c"), "ready");
        InterviewSession done = adaptive.completed("2026-01-01T01:00:00Z").withSummary(summary);
        assertThat(done.isCompleted()).isTrue();
        assertThat(done.status()).isEqualTo(SessionStatus.COMPLETED);
        assertThat(done.storedSummary()).isEqualTo(summary.withOverallScore(80f));
    }

    @Test
    void listsAreDefensivelyCopied() {
        List<String> source = new ArrayList<>(List.of("a"));
        var summary = new SessionSummary(1, "x", source, null, null, "ready");
        source.add("b");
        assertThat(summary.topStrengths()).containsExactly("a");
        assertThat(summary.priorityImprovements()).isEmpty();
        assertThatThrownBy(() -> summary.topStrengths().add("c")).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void userWithers() {
        User u = new User("u1", "Ana", "a@x.io", "h", null, null, null);
        assertThat(u.role()).isEqualTo(Role.USER);
        assertThat(u.isAdmin()).isFalse();
        assertThat(u.withRole(Role.ADMIN).isAdmin()).isTrue();
        assertThat(u.withPasswordHash("h2").passwordHash()).isEqualTo("h2");
        assertThat(u.withProfile("Bob", "Ops")).extracting(User::name, User::targetPosition)
                .containsExactly("Bob", "Ops");
        assertThat(u.withDetails("C", "c@x.io", "QA", null).role()).isEqualTo(Role.USER);
    }

    @Test
    void questionFromGenerated() {
        Question q = Question.from("q1", "s1", 2, new GeneratedQuestion("Why?", null, "beginner", 60,
                List.of("k")));
        assertThat(q.order()).isEqualTo(2);
        assertThat(q.describeForPrompt()).isEqualTo("Why? [category: General]");
        assertThat(Question.from("q2", "s1", 1, GeneratedQuestion.plain("How?")).expectedKeywords()).isEmpty();
    }

    @Test
    void feedbackFactories() {
        var analysis = new AnswerAnalysis(8, 7, 6.5f, 60, 50, 40, 65, "senior", List.of("a"), List.of("b"));
        var narrative = FeedbackNarrative.of("pos", "imp", "advice", "example", "harder");
        Feedback adaptive = Feedback.fromAdaptive("f1", "s1", "q1", "ans", analysis, narrative);
        assertThat(adaptive.sentimentScore()).isZero();
        assertThat(adaptive.strengths()).isEqualTo("pos");
        assertThat(adaptive.suggestedAnswer()).isEqualTo("example");
        assertThat(adaptive.shortComment()).isEqualTo("advice");
        assertThat(adaptive.globalScore()).isEqualTo(65f);
        assertThat(adaptive.nextDifficulty()).isEqualTo("harder");

        Feedback classic = Feedback.fromClassic("f2", "s1", "q1", "ans",
                new ClassicEvaluation(1, 2, 3, 4, "s", "i", "sa", "sc"));
        assertThat(classic.sentimentScore()).isEqualTo(3f);
        assertThat(classic.keyStrengths()).isEmpty();
        assertThat(classic.nextDifficulty()).isNull();
    }

    @Test
    void exceptionMessagesMatchTheLegacy() {
        assertThat(new SessionNotFoundException("1")).hasMessage("Session not found: 1");
        assertThat(new SessionAccessDeniedException("1")).hasMessage("Access denied to session: 1");
        assertThat(new SessionNotInProgressException("1")).hasMessage("Session is not in progress: 1");
        assertThat(new QuestionNotFoundException("q")).hasMessage("Question not found: q");
        assertThat(new QuestionNotFoundException()).hasMessage("Question not found");
        assertThat(new EmailAlreadyRegisteredException()).hasMessage("Email already registered");
        assertThat(new InvalidCredentialsException()).hasMessage("Invalid credentials");
        assertThat(new PasswordsDoNotMatchException()).hasMessage("Passwords do not match");
        assertThat(new UserNotFoundException("u")).hasMessage("User not found: u");
        assertThat(SelfActionForbiddenException.delete()).hasMessage("Cannot delete yourself");
        assertThat(SelfActionForbiddenException.demote()).hasMessage("Cannot demote yourself");
        assertThat(new InvalidCvException("x")).hasMessage("x");
        assertThat(new AiUnavailableException("down")).hasMessage("down");
        assertThat(new AiNotConfiguredException("key")).hasMessage("key");
        assertThat(new CvRecommendationUnavailableException(new RuntimeException()))
                .hasMessage("CV analysis could not produce a recommendation");
    }
}
