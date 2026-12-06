package com.pfa.interviewai.adapter.out.firestore;

import com.google.cloud.firestore.CollectionReference;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.QueryDocumentSnapshot;

import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;

import static com.pfa.interviewai.adapter.out.firestore.Futures.await;

/** Collection racine indexée par un champ « sessionId » (answers, feedback). */
final class SessionScopedCollection {

    private final Firestore firestore;
    private final CollectionReference collection;

    SessionScopedCollection(Firestore firestore, String name) {
        this.firestore = firestore;
        this.collection = firestore.collection(name);
    }

    void set(String id, Map<String, Object> data) {
        await(collection.document(id).set(data));
    }

    <T> List<T> findBySession(String sessionId, BiFunction<String, Map<String, Object>, T> mapper) {
        return bySession(sessionId).stream().map(doc -> mapper.apply(doc.getId(), doc.getData())).toList();
    }

    void deleteBySession(String sessionId) {
        List<QueryDocumentSnapshot> docs = bySession(sessionId);
        if (!docs.isEmpty()) {
            var batch = firestore.batch();
            docs.forEach(doc -> batch.delete(doc.getReference()));
            await(batch.commit());
        }
    }

    private List<QueryDocumentSnapshot> bySession(String sessionId) {
        return await(collection.whereEqualTo("sessionId", sessionId).get()).getDocuments();
    }
}
