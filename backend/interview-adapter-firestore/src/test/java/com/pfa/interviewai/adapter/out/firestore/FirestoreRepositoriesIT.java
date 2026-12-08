package com.pfa.interviewai.adapter.out.firestore;

import com.google.cloud.firestore.Firestore;
import com.pfa.interviewai.domain.model.ai.ClassicEvaluation;
import com.pfa.interviewai.domain.model.answer.Answer;
import com.pfa.interviewai.domain.model.feedback.Feedback;
import com.pfa.interviewai.domain.model.question.GeneratedQuestion;
import com.pfa.interviewai.domain.model.question.Question;
import com.pfa.interviewai.domain.model.session.Difficulty;
import com.pfa.interviewai.domain.model.session.InterviewSession;
import com.pfa.interviewai.domain.model.session.InterviewType;
import com.pfa.interviewai.domain.model.session.SessionSummary;
import com.pfa.interviewai.domain.model.user.Role;
import com.pfa.interviewai.domain.model.user.User;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.gcloud.FirestoreEmulatorContainer;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.utility.DockerImageName;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Dépôts sur l'émulateur Firestore. Si FIRESTORE_EMULATOR_HOST est défini, l'émulateur existant est
 * utilisé ; sinon Testcontainers en démarre un (test ignoré sans Docker).
 */
class FirestoreRepositoriesIT {

    private static final DockerImageName IMAGE =
            DockerImageName.parse("gcr.io/google.com/cloudsdktool/google-cloud-cli:emulators");

    static FirestoreEmulatorContainer emulator;
    static Firestore firestore;

    @BeforeAll
    static void connect() {
        String host = System.getenv("FIRESTORE_EMULATOR_HOST");
        if (host == null || host.isBlank()) {
            assumeTrue(DockerClientFactory.instance().isDockerAvailable(), "Docker indisponible");
            emulator = new FirestoreEmulatorContainer(IMAGE);
            emulator.start();
            host = emulator.getEmulatorEndpoint();
        }
        firestore = FirestoreFactory.create("demo-interview-ai", host, () -> null);
    }

    @AfterAll
    static void close() throws Exception {
        if (firestore != null) {
            firestore.close();
        }
        if (emulator != null) {
            emulator.stop();
        }
    }

    private static String id() {
        return UUID.randomUUID().toString();
    }

    @Test
    void users() {
        var repo = new FirestoreUserRepository(firestore);
        String email = id() + "@x.io";
        User u = repo.save(new User(id(), "Ana", email, "hash", Role.USER, null, "2026-01-01T00:00:00Z"));

        assertThat(repo.findById(u.id())).contains(u);
        assertThat(repo.findByEmail(email)).contains(u);
        assertThat(repo.existsByEmail("nobody-" + email)).isFalse();

        repo.update(u.withRole(Role.ADMIN));
        assertThat(repo.findById(u.id()).orElseThrow().role()).isEqualTo(Role.ADMIN);
        assertThat(repo.findAll()).extracting(User::id).contains(u.id());

        repo.delete(u.id());
        assertThat(repo.findById(u.id())).isEmpty();
    }

    @Test
    void legacyDocumentWithLowercaseRoleIsReadable() throws Exception {
        String uid = id();
        firestore.collection("users").document(uid).set(Map.of("email", "old@x.io", "role", "admin")).get();
        assertThat(new FirestoreUserRepository(firestore).findById(uid).orElseThrow().role()).isEqualTo(Role.ADMIN);
    }

    @Test
    void sessionsQuestionsAndCascadingDelete() {
        var repo = new FirestoreSessionRepository(firestore);
        String user = id();
        var older = InterviewSession.start(id(), user, InterviewType.HR, "Dev", Difficulty.JUNIOR, 2,
                "2026-01-01T10:00:00Z");
        var newer = InterviewSession.start(id(), user, InterviewType.TECHNICAL, "Dev", Difficulty.MID, 2,
                "2026-01-02T10:00:00Z");
        repo.save(older);
        repo.save(newer);

        assertThat(repo.findByUserId(user)).extracting(InterviewSession::id).containsExactly(newer.id(), older.id());

        var completed = newer.completed("2026-01-02T11:00:00Z")
                .withSummary(new SessionSummary(70, "Good", List.of("a"), List.of("b"), List.of(), "ready"));
        repo.update(completed);
        assertThat(repo.findById(newer.id())).contains(completed);

        Question q2 = Question.from(id(), newer.id(), 2, GeneratedQuestion.plain("second"));
        Question q1 = Question.from(id(), newer.id(), 1,
                new GeneratedQuestion("first", "Java", "advanced", 90, List.of("jvm")));
        repo.save(q2);
        repo.save(q1);
        assertThat(repo.findAllBySession(newer.id())).containsExactly(q1, q2);

        assertThat(repo.findAll()).extracting(InterviewSession::id).containsSubsequence(newer.id(), older.id());

        repo.delete(newer.id());
        assertThat(repo.findById(newer.id())).isEmpty();
        assertThat(repo.findAllBySession(newer.id())).isEmpty();
    }

    @Test
    void answersAndFeedbacks() {
        var answers = new FirestoreAnswerRepository(firestore);
        var feedbacks = new FirestoreFeedbackRepository(firestore);
        String session = id();
        Answer a = new Answer(id(), session, "q1", "text", "2026-01-01T00:00:00Z");
        answers.save(a);
        answers.save(new Answer(id(), "other-" + session, "q1", "x", null));
        assertThat(answers.findBySession(session)).containsExactly(a);

        Feedback f = Feedback.fromClassic(id(), session, "q1", "text",
                new ClassicEvaluation(7.5f, 6, 5, 6.5f, "s", "i", "sa", "sc"));
        feedbacks.save(f);
        Feedback read = feedbacks.findBySession(session).getFirst();
        assertThat(read.relevanceScore()).isEqualTo(7.5f);
        assertThat(read.strengths()).isEqualTo("s");
        // Champs adaptatifs absents du parcours classique : valeurs par défaut du legacy.
        assertThat(read.nextDifficulty()).isEqualTo("same");
        assertThat(read.positivePoints()).isEmpty();

        answers.deleteBySession(session);
        feedbacks.deleteBySession(session);
        assertThat(answers.findBySession(session)).isEmpty();
        assertThat(feedbacks.findBySession(session)).isEmpty();
    }
}
