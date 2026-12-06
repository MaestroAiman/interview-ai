package com.pfa.interviewai.application.service;

import com.pfa.interviewai.application.port.out.AnswerRepository;
import com.pfa.interviewai.application.port.out.FeedbackRepository;
import com.pfa.interviewai.application.port.out.IdGenerator;
import com.pfa.interviewai.application.port.out.QuestionRepository;
import com.pfa.interviewai.application.port.out.SessionRepository;
import com.pfa.interviewai.application.port.out.UserRepository;
import com.pfa.interviewai.domain.model.answer.Answer;
import com.pfa.interviewai.domain.model.feedback.Feedback;
import com.pfa.interviewai.domain.model.question.Question;
import com.pfa.interviewai.domain.model.session.InterviewSession;
import com.pfa.interviewai.domain.model.user.User;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

/** Adaptateurs de persistance en mémoire pour les tests des cas d'usage. */
final class InMemory {

    private InMemory() {
    }

    static final class Ids implements IdGenerator {
        private final AtomicInteger next = new AtomicInteger();

        @Override
        public String newId() {
            return "id-" + next.incrementAndGet();
        }
    }

    static final class Users implements UserRepository {
        final Map<String, User> byId = new LinkedHashMap<>();

        @Override
        public User save(User user) {
            byId.put(user.id(), user);
            return user;
        }

        @Override
        public void update(User user) {
            byId.put(user.id(), user);
        }

        @Override
        public Optional<User> findById(String id) {
            return Optional.ofNullable(byId.get(id));
        }

        @Override
        public Optional<User> findByEmail(String email) {
            return byId.values().stream().filter(u -> Objects.equals(u.email(), email)).findFirst();
        }

        @Override
        public boolean existsByEmail(String email) {
            return findByEmail(email).isPresent();
        }

        @Override
        public List<User> findAll() {
            return List.copyOf(byId.values());
        }

        @Override
        public void delete(String id) {
            byId.remove(id);
        }
    }

    static final class Sessions implements SessionRepository {
        final Map<String, InterviewSession> byId = new LinkedHashMap<>();

        @Override
        public void save(InterviewSession session) {
            byId.put(session.id(), session);
        }

        @Override
        public void update(InterviewSession session) {
            byId.put(session.id(), session);
        }

        @Override
        public Optional<InterviewSession> findById(String id) {
            return Optional.ofNullable(byId.get(id));
        }

        @Override
        public List<InterviewSession> findByUserId(String userId) {
            return findAll().stream().filter(s -> Objects.equals(s.userId(), userId)).toList();
        }

        @Override
        public List<InterviewSession> findAll() {
            return byId.values().stream()
                    .sorted(Comparator.comparing(InterviewSession::startedAt).reversed())
                    .toList();
        }

        @Override
        public void delete(String id) {
            byId.remove(id);
        }
    }

    static final class Questions implements QuestionRepository {
        final List<Question> all = new ArrayList<>();

        @Override
        public void save(Question question) {
            all.add(question);
        }

        @Override
        public List<Question> findAllBySession(String sessionId) {
            return all.stream().filter(q -> q.sessionId().equals(sessionId))
                    .sorted(Comparator.comparingInt(Question::order)).toList();
        }
    }

    static final class Answers implements AnswerRepository {
        final List<Answer> all = new ArrayList<>();

        @Override
        public void save(Answer answer) {
            all.add(answer);
        }

        @Override
        public List<Answer> findBySession(String sessionId) {
            return all.stream().filter(a -> a.sessionId().equals(sessionId)).toList();
        }

        @Override
        public void deleteBySession(String sessionId) {
            all.removeIf(a -> a.sessionId().equals(sessionId));
        }
    }

    static final class Feedbacks implements FeedbackRepository {
        final List<Feedback> all = new ArrayList<>();

        @Override
        public void save(Feedback feedback) {
            all.add(feedback);
        }

        @Override
        public List<Feedback> findBySession(String sessionId) {
            return all.stream().filter(f -> f.sessionId().equals(sessionId)).toList();
        }

        @Override
        public void deleteBySession(String sessionId) {
            all.removeIf(f -> f.sessionId().equals(sessionId));
        }
    }
}
