package com.pfa.interviewai.adapter.in.rest.security;

/** Extraction du jeton d'un en-tête {@code Authorization}, avec le préfixe exact du legacy (« Bearer »). */
public final class BearerToken {

    private static final String PREFIX = "Bearer ";

    private BearerToken() {
    }

    /** @return le jeton, ou null si l'en-tête est absent ou n'est pas de type Bearer */
    public static String from(String authorizationHeader) {
        if (authorizationHeader == null || !authorizationHeader.startsWith(PREFIX)) {
            return null;
        }
        return authorizationHeader.substring(PREFIX.length());
    }
}
