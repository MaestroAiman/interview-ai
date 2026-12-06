package com.pfa.interviewai.adapter.out.firestore;

import com.google.cloud.firestore.CollectionReference;
import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.Query;
import com.google.cloud.firestore.QueryDocumentSnapshot;
import com.pfa.interviewai.application.port.out.QuestionRepository;
import com.pfa.interviewai.application.port.out.SessionRepository;
import com.pfa.interviewai.domain.model.question.Question;
import com.pfa.interviewai.domain.model.session.InterviewSession;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import static com.pfa.interviewai.adapter.out.firestore.Futures.await;

/** Collection « sessions » et sa sous-collection « questions ». */
public class FirestoreSessionRepository implements SessionRepository, QuestionRepository {

    static final String COLLECTION = "sessions";
    static final String QUESTIONS = "questions";

    private final Firestore firestore;
    private final CollectionReference sessions;

    public FirestoreSessionRepository(Firestore firestore) {
        this.firestore = firestore;
        this.sessions = firestore.collection(COLLECTION);
    }

    @Override
    public void save(InterviewSession session) {
        await(sessions.document(session.id()).set(Mappers.toMap(session)));
    }

    @Override
    public void update(InterviewSession session) {
        save(session);
    }

    @Override
    public Optional<InterviewSession> findById(String id) {
        DocumentSnapshot doc = await(sessions.document(id).get());
        return doc.exists() ? Optional.of(Mappers.session(doc.getId(), doc.getData())) : Optional.empty();
    }

    @Override
    public List<InterviewSession> findByUserId(String userId) {
        // Tri en mémoire, comme le legacy, pour éviter un index composite (userId, startedAt).
        return await(sessions.whereEqualTo("userId", userId).get()).getDocuments().stream()
                .map(FirestoreSessionRepository::toSession)
                .sorted(Comparator.comparing((InterviewSession s) -> s.startedAt() != null ? s.startedAt() : "")
                        .reversed())
                .toList();
    }

    @Override
    public List<InterviewSession> findAll() {
        return await(sessions.orderBy("startedAt", Query.Direction.DESCENDING).get()).getDocuments().stream()
                .map(FirestoreSessionRepository::toSession)
                .toList();
    }

    @Override
    public void delete(String id) {
        List<QueryDocumentSnapshot> questions = await(questions(id).get()).getDocuments();
        if (!questions.isEmpty()) {
            var batch = firestore.batch();
            questions.forEach(doc -> batch.delete(doc.getReference()));
            await(batch.commit());
        }
        await(sessions.document(id).delete());
    }

    @Override
    public void save(Question question) {
        await(questions(question.sessionId()).document(question.id()).set(Mappers.toMap(question)));
    }

    @Override
    public List<Question> findAllBySession(String sessionId) {
        return await(questions(sessionId).orderBy("order").get()).getDocuments().stream()
                .map(doc -> Mappers.question(doc.getId(), sessionId, doc.getData()))
                .toList();
    }

    private CollectionReference questions(String sessionId) {
        return sessions.document(sessionId).collection(QUESTIONS);
    }

    private static InterviewSession toSession(QueryDocumentSnapshot doc) {
        return Mappers.session(doc.getId(), doc.getData());
    }
}
