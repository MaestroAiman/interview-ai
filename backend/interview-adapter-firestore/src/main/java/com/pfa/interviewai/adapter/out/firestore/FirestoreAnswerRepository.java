package com.pfa.interviewai.adapter.out.firestore;

import com.google.cloud.firestore.Firestore;
import com.pfa.interviewai.application.port.out.AnswerRepository;
import com.pfa.interviewai.domain.model.answer.Answer;

import java.util.List;

public class FirestoreAnswerRepository implements AnswerRepository {

    static final String COLLECTION = "answers";

    private final SessionScopedCollection collection;

    public FirestoreAnswerRepository(Firestore firestore) {
        this.collection = new SessionScopedCollection(firestore, COLLECTION);
    }

    @Override
    public void save(Answer answer) {
        collection.set(answer.id(), Mappers.toMap(answer));
    }

    @Override
    public List<Answer> findBySession(String sessionId) {
        return collection.findBySession(sessionId, Mappers::answer);
    }

    @Override
    public void deleteBySession(String sessionId) {
        collection.deleteBySession(sessionId);
    }
}
