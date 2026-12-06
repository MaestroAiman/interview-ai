package com.pfa.interviewai.adapter.in.rest.controller;

/** Petites aides partagées par les contrôleurs. */
final class Requests {

    private Requests() {
    }

    /**
     * Corps absent : le legacy échouait sur un NullPointerException, donc 500. L'exception est traduite
     * par le profil d'erreur de l'endpoint.
     */
    static <T> T require(T body) {
        if (body == null) {
            throw new IllegalStateException("Missing request body");
        }
        return body;
    }

    static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    /** Entier de requête tolérant : absent ou illisible, on prend la valeur par défaut. */
    static int intParam(String raw, int defaultValue) {
        if (raw == null || raw.isBlank()) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }
}
