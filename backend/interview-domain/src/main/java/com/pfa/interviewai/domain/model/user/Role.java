package com.pfa.interviewai.domain.model.user;

public enum Role {
    USER, ADMIN;

    /** Reproduit la normalisation du legacy : trim, majuscules, USER par défaut (et pour toute valeur inconnue). */
    public static Role normalize(String raw) {
        if (raw == null || raw.isBlank()) {
            return USER;
        }
        String value = raw.trim().toUpperCase(java.util.Locale.ROOT);
        return ADMIN.name().equals(value) ? ADMIN : USER;
    }
}
