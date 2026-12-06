package com.pfa.interviewai.application.service;

import com.pfa.interviewai.application.port.in.GetProfileUseCase;
import com.pfa.interviewai.application.port.in.UpdateProfileUseCase;
import com.pfa.interviewai.application.port.out.UserRepository;
import com.pfa.interviewai.domain.exception.UserNotFoundException;
import com.pfa.interviewai.domain.model.user.User;

public class ProfileService implements GetProfileUseCase, UpdateProfileUseCase {

    private final UserRepository users;

    public ProfileService(UserRepository users) {
        this.users = users;
    }

    @Override
    public ProfileView getProfile(String userId) {
        User user = users.findById(userId).orElseThrow(() -> new UserNotFoundException(userId));
        return new ProfileView(
                orEmpty(user.name()),
                orEmpty(user.email()),
                orEmpty(user.targetPosition()),
                user.role().name());
    }

    @Override
    public void updateProfile(UpdateProfileCommand command) {
        User user = users.findById(command.userId())
                .orElseThrow(() -> new UserNotFoundException(command.userId()));
        String target = command.targetPosition() != null ? command.targetPosition().trim() : "";
        users.update(user.withProfile(command.name().trim(), target));
    }

    private static String orEmpty(String value) {
        return value != null ? value : "";
    }
}
