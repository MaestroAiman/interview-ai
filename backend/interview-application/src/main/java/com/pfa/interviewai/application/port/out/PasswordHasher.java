package com.pfa.interviewai.application.port.out;

public interface PasswordHasher {

    String hash(String rawPassword);

    boolean matches(String rawPassword, String storedHash);

    /** Vrai pour un ancien hash SHA-256, à remplacer par BCrypt après une connexion réussie. */
    boolean isLegacy(String storedHash);
}
