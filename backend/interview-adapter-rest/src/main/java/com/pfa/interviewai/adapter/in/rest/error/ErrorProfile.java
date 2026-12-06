package com.pfa.interviewai.adapter.in.rest.error;

/**
 * Traduction des exceptions propre à chaque groupe d'endpoints : le legacy n'attrapait pas les mêmes
 * exceptions d'un contrôleur à l'autre (MIGRATION_PLAN.md §4.1 et table du §6.4).
 * La correspondance est centralisée dans {@link LegacyErrorTranslator}.
 */
public enum ErrorProfile {
    /** Toute erreur inattendue : 500 {"error":"Internal server error"}. */
    DEFAULT,
    /** POST /auth/register : 409 si l'email existe, 400 pour une autre erreur métier. */
    AUTH_REGISTER,
    /** POST /auth/login : 401 pour une erreur métier. */
    AUTH_LOGIN,
    /** /profile : 404 « User not found » (sans id), 500 « Internal error ». */
    PROFILE,
    /** POST /sessions/start : 503 si l'IA est indisponible, 400 pour toute erreur métier. */
    SESSION_START,
    /** POST /sessions/{id}/answer : 404 si introuvable, 400 sinon (y compris « Access denied »). */
    SESSION_ANSWER,
    /** GET /sessions/{id}, POST /sessions/{id}/end, GET /history/{id}/details : 404, 403 ou 400. */
    SESSION_READ,
    /** POST /session/answer (parcours classique) : 500 pour toute erreur. */
    CLASSIC_ANSWER,
    /** POST /cv/analyze : 400 CV invalide, 503 IA indisponible, 502 sinon. */
    CV,
    /** POST /admin/users : 409 si l'email existe, 500 sinon. */
    ADMIN_CREATE,
    /** Autres endpoints admin : 400 pour une action sur soi-même, 500 sinon (y compris un id inconnu, A10). */
    ADMIN
}
