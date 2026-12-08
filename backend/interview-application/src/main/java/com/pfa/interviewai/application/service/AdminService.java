package com.pfa.interviewai.application.service;

import com.pfa.interviewai.application.port.in.DeleteSessionUseCase;
import com.pfa.interviewai.application.port.in.GetAdminDashboardUseCase;
import com.pfa.interviewai.application.port.in.ManageUsersUseCase;
import com.pfa.interviewai.application.port.out.AnswerRepository;
import com.pfa.interviewai.application.port.out.FeedbackRepository;
import com.pfa.interviewai.application.port.out.IdGenerator;
import com.pfa.interviewai.application.port.out.PasswordHasher;
import com.pfa.interviewai.application.port.out.SessionRepository;
import com.pfa.interviewai.application.port.out.UserRepository;
import com.pfa.interviewai.domain.exception.EmailAlreadyRegisteredException;
import com.pfa.interviewai.domain.exception.SelfActionForbiddenException;
import com.pfa.interviewai.domain.exception.UserNotFoundException;
import com.pfa.interviewai.domain.model.session.InterviewSession;
import com.pfa.interviewai.domain.model.session.SessionStatus;
import com.pfa.interviewai.domain.model.user.Role;
import com.pfa.interviewai.domain.model.user.User;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

/** Administration (endpoints 15 à 22). */
public class AdminService implements GetAdminDashboardUseCase, ManageUsersUseCase, DeleteSessionUseCase {

    private final UserRepository users;
    private final SessionRepository sessions;
    private final AnswerRepository answers;
    private final FeedbackRepository feedbacks;
    private final PasswordHasher hasher;
    private final IdGenerator ids;
    private final Clock clock;

    public AdminService(UserRepository users, SessionRepository sessions, AnswerRepository answers,
                        FeedbackRepository feedbacks, PasswordHasher hasher, IdGenerator ids, Clock clock) {
        this.users = users;
        this.sessions = sessions;
        this.answers = answers;
        this.feedbacks = feedbacks;
        this.hasher = hasher;
        this.ids = ids;
        this.clock = clock;
    }

    @Override
    public AdminDashboardView getDashboard() {
        long totalUsers = users.findAll().size();
        List<InterviewSession> all = sessions.findAll();
        long completed = 0;
        long inProgress = 0;
        long scored = 0;
        double scoreSum = 0;
        for (InterviewSession s : all) {
            if (s.status() == SessionStatus.COMPLETED) {
                completed++;
                if (s.overallScore() > 0) {
                    scoreSum += s.overallScore();
                    scored++;
                }
            } else if (s.status() == SessionStatus.IN_PROGRESS) {
                inProgress++;
            }
        }
        float average = scored > 0 ? (float) (scoreSum / scored) : 0f;
        return new AdminDashboardView(totalUsers, completed, inProgress, average, all);
    }

    @Override
    public List<User> listUsers() {
        return users.findAll();
    }

    @Override
    public User createUser(CreateUserCommand c) {
        if (users.existsByEmail(c.email())) {
            throw new EmailAlreadyRegisteredException();
        }
        return users.save(new User(ids.newId(), c.name(), c.email(), hasher.hash(c.password()),
                Role.normalize(c.role()), c.targetPosition(), Instant.now(clock).toString()));
    }

    @Override
    public void updateUser(UpdateUserCommand c) {
        User user = find(c.userId());
        Role role = c.role() != null ? Role.normalize(c.role()) : null;
        users.update(user.withDetails(c.name(), c.email(), c.targetPosition(), role));
    }

    @Override
    public void deleteUser(String actorId, String userId) {
        if (Objects.equals(actorId, userId)) {
            throw SelfActionForbiddenException.delete();
        }
        // Comme le legacy : seules les données du compte sont supprimées, pas ses sessions.
        users.delete(userId);
    }

    @Override
    public void promote(String userId) {
        users.update(find(userId).withRole(Role.ADMIN));
    }

    @Override
    public void demote(String actorId, String userId) {
        if (Objects.equals(actorId, userId)) {
            throw SelfActionForbiddenException.demote();
        }
        users.update(find(userId).withRole(Role.USER));
    }

    @Override
    public void deleteSession(String sessionId) {
        feedbacks.deleteBySession(sessionId);
        answers.deleteBySession(sessionId);
        sessions.delete(sessionId);
    }

    private User find(String userId) {
        return users.findById(userId).orElseThrow(() -> new UserNotFoundException(userId));
    }
}
