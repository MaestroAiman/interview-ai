package com.pfa.interviewai.application.service;

import com.pfa.interviewai.application.port.in.GetSessionDetailsUseCase.Requester;
import com.pfa.interviewai.application.port.in.LoginUseCase.LoginCommand;
import com.pfa.interviewai.application.port.in.ManageUsersUseCase.CreateUserCommand;
import com.pfa.interviewai.application.port.in.ManageUsersUseCase.UpdateUserCommand;
import com.pfa.interviewai.application.port.in.RegisterUserUseCase.RegisterCommand;
import com.pfa.interviewai.application.port.in.SubmitClassicAnswerUseCase.ClassicAnswerCommand;
import com.pfa.interviewai.application.port.in.UpdateProfileUseCase.UpdateProfileCommand;
import com.pfa.interviewai.application.port.out.AccessTokenIssuer;
import com.pfa.interviewai.application.port.out.PasswordHasher;
import com.pfa.interviewai.domain.exception.AiNotConfiguredException;
import com.pfa.interviewai.domain.exception.AiUnavailableException;
import com.pfa.interviewai.domain.exception.CvRecommendationUnavailableException;
import com.pfa.interviewai.domain.exception.EmailAlreadyRegisteredException;
import com.pfa.interviewai.domain.exception.InvalidCredentialsException;
import com.pfa.interviewai.domain.exception.InvalidCvException;
import com.pfa.interviewai.domain.exception.SelfActionForbiddenException;
import com.pfa.interviewai.domain.exception.SessionAccessDeniedException;
import com.pfa.interviewai.domain.model.ai.AiProviderName;
import com.pfa.interviewai.domain.model.question.GeneratedQuestion;
import com.pfa.interviewai.domain.model.question.Question;
import com.pfa.interviewai.domain.model.session.Difficulty;
import com.pfa.interviewai.domain.model.session.InterviewSession;
import com.pfa.interviewai.domain.model.session.InterviewType;
import com.pfa.interviewai.domain.model.session.SessionStatus;
import com.pfa.interviewai.domain.model.user.Role;
import com.pfa.interviewai.domain.model.user.User;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OtherServicesTest {

    private final Clock clock = Clock.fixed(Instant.parse("2026-03-10T12:00:00Z"), ZoneOffset.UTC);
    private final InMemory.Users users = new InMemory.Users();
    private final InMemory.Sessions sessions = new InMemory.Sessions();
    private final InMemory.Questions questions = new InMemory.Questions();
    private final InMemory.Answers answers = new InMemory.Answers();
    private final InMemory.Feedbacks feedbacks = new InMemory.Feedbacks();
    private final InMemory.Ids ids = new InMemory.Ids();
    private final FakeAi.Registry ai = new FakeAi.Registry();

    /** « Hash » réversible : bcrypt:pwd ; les hash « sha:… » sont considérés comme anciens. */
    private final PasswordHasher hasher = new PasswordHasher() {
        @Override
        public String hash(String raw) {
            return "bcrypt:" + raw;
        }

        @Override
        public boolean matches(String raw, String stored) {
            return stored.endsWith(":" + raw);
        }

        @Override
        public boolean isLegacy(String stored) {
            return stored.startsWith("sha:");
        }
    };
    private final AccessTokenIssuer tokens = (email, userId, role) -> "jwt(" + email + "," + userId + "," + role + ")";

    private InterviewSession session(String id, String user, SessionStatus status, float score, String startedAt) {
        return new InterviewSession(id, user, InterviewType.TECHNICAL, "Dev", Difficulty.MID, status, 2, score, 0, 0,
                0, startedAt, null, null, null, null, null, null);
    }

    @Nested
    class Auth {
        private final AuthService service = new AuthService(users, hasher, tokens, ids, clock);

        @Test
        void registerThenLogin() {
            var registered = service.register(new RegisterCommand("Ana", "ana@x.io", "secret"));
            assertThat(registered.role()).isEqualTo("USER");
            assertThat(registered.token()).isEqualTo("jwt(ana@x.io," + registered.userId() + ",USER)");
            assertThat(users.byId.get(registered.userId()).passwordHash()).isEqualTo("bcrypt:secret");

            var logged = service.login(new LoginCommand("ana@x.io", "secret"));
            assertThat(logged.name()).isEqualTo("Ana");
        }

        @Test
        void duplicateEmailAndBadPassword() {
            service.register(new RegisterCommand("Ana", "ana@x.io", "secret"));
            assertThatThrownBy(() -> service.register(new RegisterCommand("B", "ana@x.io", "x")))
                    .isInstanceOf(EmailAlreadyRegisteredException.class).hasMessage("Email already registered");
            assertThatThrownBy(() -> service.login(new LoginCommand("ana@x.io", "bad")))
                    .isInstanceOf(InvalidCredentialsException.class).hasMessage("Invalid credentials");
            assertThatThrownBy(() -> service.login(new LoginCommand("nobody@x.io", "bad")))
                    .isInstanceOf(InvalidCredentialsException.class);
        }

        @Test
        void legacyHashIsUpgradedOnLogin() {
            users.save(new User("u9", "Old", "old@x.io", "sha:pw", Role.ADMIN, null, null));
            var result = service.login(new LoginCommand("old@x.io", "pw"));
            assertThat(result.role()).isEqualTo("ADMIN");
            assertThat(users.byId.get("u9").passwordHash()).isEqualTo("bcrypt:pw");
        }
    }

    @Nested
    class Profile {
        private final ProfileService service = new ProfileService(users);

        @Test
        void nullFieldsBecomeEmptyAndUpdateTrims() {
            users.save(new User("u1", null, "a@x.io", "h", null, null, null));
            var view = service.getProfile("u1");
            assertThat(view.name()).isEmpty();
            assertThat(view.role()).isEqualTo("USER");

            service.updateProfile(new UpdateProfileCommand("u1", "  Ana ", null));
            assertThat(users.byId.get("u1").name()).isEqualTo("Ana");
            assertThat(users.byId.get("u1").targetPosition()).isEmpty();
        }
    }

    @Nested
    class Classic {
        private final ClassicSessionService service = new ClassicSessionService(sessions, questions, feedbacks, ai,
                ids, clock);

        @Test
        void answersUntilCompletionAndChecksOwnership() {
            sessions.save(session("s1", "u1", SessionStatus.IN_PROGRESS, 0, "2026-03-10T10:00:00Z"));
            Question q1 = Question.from("q1", "s1", 1, GeneratedQuestion.plain("one"));
            Question q2 = Question.from("q2", "s1", 2, GeneratedQuestion.plain("two"));
            questions.save(q1);
            questions.save(q2);

            assertThatThrownBy(() -> service.submit(new ClassicAnswerCommand("u2", "s1", "q1", "a", null)))
                    .isInstanceOf(SessionAccessDeniedException.class);

            var first = service.submit(new ClassicAnswerCommand("u1", "s1", "q1", "a", null));
            assertThat(first.nextQuestion()).isEqualTo(q2);
            assertThat(sessions.byId.get("s1").isInProgress()).isTrue();

            var last = service.submit(new ClassicAnswerCommand("u1", "s1", "q2", "b", AiProviderName.CLAUDE));
            assertThat(last.nextQuestion()).isNull();
            InterviewSession done = sessions.byId.get("s1");
            assertThat(done.status()).isEqualTo(SessionStatus.COMPLETED);
            assertThat(done.overallScore()).isEqualTo(7f);
            assertThat(done.sentimentAvg()).isEqualTo(4f);
            assertThat(ai.claude().calls).containsExactly("evaluateAnswer");
        }
    }

    @Nested
    class History {
        private final HistoryService service = new HistoryService(sessions, questions, answers, feedbacks, clock);

        @Test
        void paginatesNewestFirst() {
            for (int i = 1; i <= 5; i++) {
                sessions.save(session("s" + i, "u1", SessionStatus.COMPLETED, i, "2026-03-0" + i + "T10:00:00Z"));
            }
            sessions.save(session("other", "u2", SessionStatus.COMPLETED, 1, "2026-03-09T10:00:00Z"));
            var page = service.getPage("u1", 1, 2);
            assertThat(page.total()).isEqualTo(5);
            assertThat(page.content()).extracting(InterviewSession::id).containsExactly("s3", "s2");
            assertThat(service.getPage("u1", 9, 2).content()).isEmpty();
        }

        @Test
        void adminSeesAnySessionOwnerOnlyTheirs() {
            sessions.save(session("s1", "u1", SessionStatus.COMPLETED, 5, "2026-03-01T10:00:00Z"));
            assertThat(service.getDetails(new Requester("admin", true), "s1").session().id()).isEqualTo("s1");
            assertThatThrownBy(() -> service.getDetails(new Requester("u2", false), "s1"))
                    .isInstanceOf(SessionAccessDeniedException.class);
        }

        @Test
        void dashboardUsesClockAndZone() {
            sessions.save(session("s1", "u1", SessionStatus.COMPLETED, 6, "2026-03-10T09:00:00Z"));
            var dashboard = service.getDashboard("u1", ZoneId.of("Europe/Paris"));
            assertThat(dashboard.streakDays()).isEqualTo(1);
            assertThat(service.getProgress("u1").scores()).containsExactly(6f);
        }
    }

    @Nested
    class Cv {
        private String extracted = "x".repeat(150);
        private final CvAnalysisService service = new CvAnalysisService(pdf -> extracted, ai);

        @Test
        void tooShortTextIsRejected() {
            extracted = "short";
            assertThatThrownBy(() -> service.analyze(new byte[0], null))
                    .isInstanceOf(InvalidCvException.class)
                    .hasMessageContaining("no extractable text");
        }

        @Test
        void aiErrorsAreClassified() {
            assertThat(service.analyze(new byte[0], null).position()).isEqualTo("Backend Dev");

            ai.ollama().cv = () -> {
                throw new AiUnavailableException("down");
            };
            assertThatThrownBy(() -> service.analyze(new byte[0], null)).isInstanceOf(AiUnavailableException.class);

            ai.ollama().cv = () -> {
                throw new IllegalStateException("bad json");
            };
            assertThatThrownBy(() -> service.analyze(new byte[0], null))
                    .isInstanceOf(CvRecommendationUnavailableException.class)
                    .hasMessage("CV analysis could not produce a recommendation");
        }
    }

    @Nested
    class Health {
        private final AiHealthService service = new AiHealthService(ai);

        @Test
        void reportsReachableAndUnreachableProviders() {
            var ok = service.check(null);
            assertThat(ok.provider()).isEqualTo("ollama");
            assertThat(ok.status()).isEqualTo("ok");
            assertThat(ok.message()).isEqualTo("ollama API is reachable");
            assertThat(ok.url()).isEqualTo("http://ollama:11434");

            ai.claude().ping = () -> {
                throw new AiNotConfiguredException("no key");
            };
            var missingKey = service.check(AiProviderName.CLAUDE);
            assertThat(missingKey.reachable()).isFalse();
            assertThat(missingKey.message()).isEqualTo("ANTHROPIC_API_KEY non configuré sur le serveur");
            assertThat(missingKey.url()).isNull();

            ai.ollama().ping = () -> false;
            assertThat(service.check(null).message()).isEqualTo("Make sure Ollama is running: ollama serve");
        }
    }

    @Nested
    class Admin {
        private final AdminService service = new AdminService(users, sessions, answers, feedbacks, hasher, ids,
                clock);

        @Test
        void dashboardCountsAndAveragesOnlyScoredCompletedSessions() {
            users.save(new User("u1", "A", "a@x.io", "h", Role.USER, null, null));
            sessions.save(session("s1", "u1", SessionStatus.COMPLETED, 8, "2026-03-01T00:00:00Z"));
            sessions.save(session("s2", "u1", SessionStatus.COMPLETED, 0, "2026-03-02T00:00:00Z"));
            sessions.save(session("s3", "u1", SessionStatus.IN_PROGRESS, 0, "2026-03-03T00:00:00Z"));
            var d = service.getDashboard();
            assertThat(d.totalUsers()).isEqualTo(1);
            assertThat(d.completedSessions()).isEqualTo(2);
            assertThat(d.inProgressSessions()).isEqualTo(1);
            assertThat(d.platformAvgScore()).isEqualTo(8f);
        }

        @Test
        void manageUsers() {
            User created = service.createUser(new CreateUserCommand("B", "b@x.io", "pw", "admin", "Dev"));
            assertThat(created.role()).isEqualTo(Role.ADMIN);
            assertThat(created.createdAt()).isEqualTo("2026-03-10T12:00:00Z");
            assertThatThrownBy(() -> service.createUser(new CreateUserCommand("B", "b@x.io", "pw", null, null)))
                    .isInstanceOf(EmailAlreadyRegisteredException.class);

            service.demote("someone-else", created.id());
            assertThat(users.byId.get(created.id()).role()).isEqualTo(Role.USER);
            service.promote(created.id());
            assertThat(users.byId.get(created.id()).role()).isEqualTo(Role.ADMIN);

            service.updateUser(new UpdateUserCommand(created.id(), "C", "c@x.io", "Ops", null));
            assertThat(users.byId.get(created.id())).extracting(User::name, User::email, User::role)
                    .containsExactly("C", "c@x.io", Role.ADMIN);

            assertThatThrownBy(() -> service.deleteUser(created.id(), created.id()))
                    .isInstanceOf(SelfActionForbiddenException.class).hasMessage("Cannot delete yourself");
            assertThatThrownBy(() -> service.demote(created.id(), created.id()))
                    .hasMessage("Cannot demote yourself");
            service.deleteUser("admin", created.id());
            assertThat(users.byId).isEmpty();
        }

        @Test
        void deleteSessionCascades() {
            sessions.save(session("s1", "u1", SessionStatus.COMPLETED, 8, "2026-03-01T00:00:00Z"));
            feedbacks.save(com.pfa.interviewai.domain.model.feedback.Feedback.fromClassic("f", "s1", "q", "a",
                    new com.pfa.interviewai.domain.model.ai.ClassicEvaluation(1, 1, 1, 1, "", "", "", "")));
            service.deleteSession("s1");
            assertThat(sessions.byId).isEmpty();
            assertThat(feedbacks.all).isEmpty();
        }
    }

    @Nested
    class Benchmark {
        @Test
        void runsBothProvidersAndCapturesErrors() {
            ai.ollama().failure = new AiUnavailableException("Ollama request timed out");
            var result = new BenchmarkService(ai, Runnable::run).benchmark(null);
            assertThat(result.operation()).isEqualTo("generateQuestions");
            assertThat(result.prompt()).isEqualTo("TECHNICAL | Software Engineer | MID | count=3");
            assertThat(result.claude().status()).isEqualTo("success");
            assertThat(result.claude().response()).isEqualTo("[claude q1, claude q2, claude q3]");
            assertThat(result.ollama().status()).isEqualTo("error");
            assertThat(result.ollama().error()).isEqualTo("Ollama request timed out");
        }
    }
}
