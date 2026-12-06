package com.pfa.interviewai.adapter.in.rest;

/**
 * Réglages de l'adaptateur REST, fournis par le bootstrap (l'adaptateur ne lit pas la configuration Spring
 * lui-même).
 *
 * @param cookie       cookie d'authentification du web (ADR-07)
 * @param metricsToken jeton statique accepté par GET /api/metrics (Prometheus)
 */
public record RestSettings(Cookie cookie, String metricsToken) {

    /** Cookie HttpOnly {@code interview_jwt} posé au login et supprimé au logout. */
    public record Cookie(String name, String path, String sameSite, boolean secure, long maxAgeSeconds) {
    }
}
