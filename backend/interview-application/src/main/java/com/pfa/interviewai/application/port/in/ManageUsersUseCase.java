package com.pfa.interviewai.application.port.in;

import com.pfa.interviewai.domain.model.user.User;

import java.util.List;

public interface ManageUsersUseCase {

    List<User> listUsers();

    User createUser(CreateUserCommand command);

    void updateUser(UpdateUserCommand command);

    void deleteUser(String actorId, String userId);

    void promote(String userId);

    void demote(String actorId, String userId);

    record CreateUserCommand(String name, String email, String password, String role, String targetPosition) {
    }

    /** role null : rôle inchangé. */
    record UpdateUserCommand(String userId, String name, String email, String targetPosition, String role) {
    }
}
