package com.pfa.interviewai.application.port.in;

public interface UpdateProfileUseCase {

    void updateProfile(UpdateProfileCommand command);

    record UpdateProfileCommand(String userId, String name, String targetPosition) {
    }
}
