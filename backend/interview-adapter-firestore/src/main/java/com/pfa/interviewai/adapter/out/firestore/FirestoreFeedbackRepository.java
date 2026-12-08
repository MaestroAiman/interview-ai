package com.pfa.interviewai.adapter.out.firestore;

import com.google.cloud.firestore.Firestore;
import com.pfa.interviewai.application.port.out.FeedbackRepository;
import com.pfa.interviewai.domain.model.feedback.Feedback;

import java.util.List;

public class FirestoreFeedbackRepository implements FeedbackRepository {

    static final String COLLECTION = "feedback";

    private final SessionScopedCollection collection;

    public FirestoreFeedbackRepository(Firestore firestore) {
        this.collection = new SessionScopedCollection(firestore, COLLECTION);
    }

    @Override
    public void save(Feedback feedback) {
        collection.set(feedback.id(), Mappers.toMap(feedback));
    }

    @Override
    public List<Feedback> findBySession(String sessionId) {
        return collection.findBySession(sessionId, Mappers::feedback);
    }

    @Override
    public void deleteBySession(String sessionId) {
        collection.deleteBySession(sessionId);
    }
}
