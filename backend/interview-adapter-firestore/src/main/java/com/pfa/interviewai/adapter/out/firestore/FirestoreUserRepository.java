package com.pfa.interviewai.adapter.out.firestore;

import com.google.cloud.firestore.CollectionReference;
import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.QuerySnapshot;
import com.pfa.interviewai.application.port.out.UserRepository;
import com.pfa.interviewai.domain.model.user.User;

import java.util.List;
import java.util.Optional;

import static com.pfa.interviewai.adapter.out.firestore.Futures.await;

public class FirestoreUserRepository implements UserRepository {

    static final String COLLECTION = "users";

    private final CollectionReference users;

    public FirestoreUserRepository(Firestore firestore) {
        this.users = firestore.collection(COLLECTION);
    }

    @Override
    public User save(User user) {
        await(users.document(user.id()).set(Mappers.toMap(user)));
        return user;
    }

    @Override
    public void update(User user) {
        save(user);
    }

    @Override
    public Optional<User> findById(String id) {
        DocumentSnapshot doc = await(users.document(id).get());
        return doc.exists() ? Optional.of(Mappers.user(doc.getId(), doc.getData())) : Optional.empty();
    }

    @Override
    public Optional<User> findByEmail(String email) {
        QuerySnapshot query = await(users.whereEqualTo("email", email).get());
        return query.getDocuments().stream().findFirst().map(doc -> Mappers.user(doc.getId(), doc.getData()));
    }

    @Override
    public boolean existsByEmail(String email) {
        return findByEmail(email).isPresent();
    }

    @Override
    public List<User> findAll() {
        return await(users.get()).getDocuments().stream()
                .map(doc -> Mappers.user(doc.getId(), doc.getData()))
                .toList();
    }

    @Override
    public void delete(String id) {
        await(users.document(id).delete());
    }
}
