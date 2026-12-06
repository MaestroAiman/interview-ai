package com.pfa.interviewai.application.port.in;

public interface GetProfileUseCase {

    /** Champs absents remplacés par "" (et role par "USER"), comme le legacy. */
    ProfileView getProfile(String userId);

    record ProfileView(String name, String email, String targetPosition, String role) {
    }
}
