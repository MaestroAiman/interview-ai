package com.pfa.interviewai.application.port.out;

import java.util.Optional;

public interface AccessTokenVerifier {

    /** Jeton vide si la signature, l'expiration ou le format sont invalides. */
    Optional<AuthenticatedUser> verify(String token);

    record AuthenticatedUser(String userId, String email, String role) {

        public boolean isAdmin() {
            return "ADMIN".equals(role);
        }
    }
}
