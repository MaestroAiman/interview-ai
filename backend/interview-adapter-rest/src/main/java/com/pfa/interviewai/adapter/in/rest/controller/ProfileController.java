package com.pfa.interviewai.adapter.in.rest.controller;

import com.pfa.interviewai.adapter.in.rest.dto.MessageResponse;
import com.pfa.interviewai.adapter.in.rest.dto.ProfileResponse;
import com.pfa.interviewai.adapter.in.rest.dto.UpdateProfileRequest;
import com.pfa.interviewai.adapter.in.rest.error.ApiException;
import com.pfa.interviewai.adapter.in.rest.error.ErrorProfile;
import com.pfa.interviewai.adapter.in.rest.error.LegacyErrors;
import com.pfa.interviewai.application.port.in.GetProfileUseCase;
import com.pfa.interviewai.application.port.in.GetProfileUseCase.ProfileView;
import com.pfa.interviewai.application.port.in.UpdateProfileUseCase;
import com.pfa.interviewai.application.port.in.UpdateProfileUseCase.UpdateProfileCommand;
import com.pfa.interviewai.application.port.out.AccessTokenVerifier.AuthenticatedUser;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Endpoints 4 et 5 ; messages de validation en français, comme le legacy. */
@RestController
@RequestMapping("/api/profile")
@LegacyErrors(ErrorProfile.PROFILE)
class ProfileController {

    static final String NAME_REQUIRED = "Le nom est requis";
    static final String NAME_TOO_LONG = "Nom trop long (max 100 caractères)";
    static final String UPDATED = "Profil mis à jour";
    static final int MAX_NAME_LENGTH = 100;

    private final GetProfileUseCase getProfile;
    private final UpdateProfileUseCase updateProfile;

    ProfileController(GetProfileUseCase getProfile, UpdateProfileUseCase updateProfile) {
        this.getProfile = getProfile;
        this.updateProfile = updateProfile;
    }

    @GetMapping
    ProfileResponse get(@AuthenticationPrincipal AuthenticatedUser user) {
        ProfileView view = getProfile.getProfile(user.userId());
        return new ProfileResponse(user.userId(), view.name(), view.email(), view.targetPosition(), view.role());
    }

    @PutMapping
    MessageResponse update(@AuthenticationPrincipal AuthenticatedUser user,
                           @RequestBody(required = false) UpdateProfileRequest request) {
        if (request == null || Requests.isBlank(request.name())) {
            throw ApiException.badRequest(NAME_REQUIRED);
        }
        if (request.name().length() > MAX_NAME_LENGTH) {
            throw ApiException.badRequest(NAME_TOO_LONG);
        }
        updateProfile.updateProfile(new UpdateProfileCommand(user.userId(), request.name(), request.targetPosition()));
        return new MessageResponse(UPDATED);
    }
}
