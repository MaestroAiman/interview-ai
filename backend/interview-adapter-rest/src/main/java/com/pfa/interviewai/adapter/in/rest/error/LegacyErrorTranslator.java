package com.pfa.interviewai.adapter.in.rest.error;

import com.pfa.interviewai.domain.exception.AiUnavailableException;
import com.pfa.interviewai.domain.exception.DomainException;
import com.pfa.interviewai.domain.exception.EmailAlreadyRegisteredException;
import com.pfa.interviewai.domain.exception.InvalidCvException;
import com.pfa.interviewai.domain.exception.QuestionNotFoundException;
import com.pfa.interviewai.domain.exception.SelfActionForbiddenException;
import com.pfa.interviewai.domain.exception.SessionAccessDeniedException;
import com.pfa.interviewai.domain.exception.SessionNotFoundException;
import com.pfa.interviewai.domain.exception.UserNotFoundException;
import org.springframework.http.HttpStatus;

/**
 * Statut et message renvoyés pour une exception, selon le profil de l'endpoint. Reproduit les blocs
 * {@code catch} des contrôleurs JAX-RS du legacy (MIGRATION_PLAN.md §6.4).
 */
public final class LegacyErrorTranslator {

    public static final String INTERNAL_SERVER_ERROR = "Internal server error";
    static final String PROFILE_INTERNAL_ERROR = "Internal error";
    static final String PROFILE_USER_NOT_FOUND = "User not found";
    static final String AI_UNAVAILABLE_PREFIX = "AI service unavailable: ";
    static final String CV_AI_UNAVAILABLE = "AI service temporarily unavailable";
    static final String CV_NO_RECOMMENDATION = "CV analysis could not produce a recommendation";

    private LegacyErrorTranslator() {
    }

    /** Réponse d'erreur : statut et texte du champ {@code error}. */
    public record Translation(HttpStatus status, String message) {
    }

    public static Translation translate(ErrorProfile profile, Throwable e) {
        if (e instanceof ApiException api) {
            return new Translation(api.status(), api.getMessage());
        }
        return switch (profile) {
            case AUTH_REGISTER -> e instanceof EmailAlreadyRegisteredException ? of(HttpStatus.CONFLICT, e)
                    : e instanceof DomainException ? of(HttpStatus.BAD_REQUEST, e) : internal();
            case AUTH_LOGIN -> e instanceof DomainException ? of(HttpStatus.UNAUTHORIZED, e) : internal();
            case PROFILE -> e instanceof UserNotFoundException
                    ? new Translation(HttpStatus.NOT_FOUND, PROFILE_USER_NOT_FOUND)
                    : new Translation(HttpStatus.INTERNAL_SERVER_ERROR, PROFILE_INTERNAL_ERROR);
            case SESSION_START -> e instanceof AiUnavailableException ? aiUnavailable(e)
                    : e instanceof DomainException ? of(HttpStatus.BAD_REQUEST, e) : internal();
            case SESSION_ANSWER -> e instanceof AiUnavailableException ? aiUnavailable(e)
                    : isNotFound(e) ? of(HttpStatus.NOT_FOUND, e)
                    : e instanceof DomainException ? of(HttpStatus.BAD_REQUEST, e) : internal();
            case SESSION_READ -> e instanceof AiUnavailableException ? aiUnavailable(e)
                    : isNotFound(e) ? of(HttpStatus.NOT_FOUND, e)
                    : e instanceof SessionAccessDeniedException ? of(HttpStatus.FORBIDDEN, e)
                    : e instanceof DomainException ? of(HttpStatus.BAD_REQUEST, e) : internal();
            case CV -> e instanceof InvalidCvException ? of(HttpStatus.BAD_REQUEST, e)
                    : e instanceof AiUnavailableException
                    ? new Translation(HttpStatus.SERVICE_UNAVAILABLE, CV_AI_UNAVAILABLE)
                    : new Translation(HttpStatus.BAD_GATEWAY, CV_NO_RECOMMENDATION);
            case ADMIN_CREATE -> e instanceof EmailAlreadyRegisteredException ? of(HttpStatus.CONFLICT, e) : internal();
            case ADMIN -> e instanceof SelfActionForbiddenException ? of(HttpStatus.BAD_REQUEST, e) : internal();
            case CLASSIC_ANSWER, DEFAULT -> internal();
        };
    }

    private static boolean isNotFound(Throwable e) {
        return e instanceof SessionNotFoundException || e instanceof QuestionNotFoundException;
    }

    private static Translation aiUnavailable(Throwable e) {
        return new Translation(HttpStatus.SERVICE_UNAVAILABLE, AI_UNAVAILABLE_PREFIX + e.getMessage());
    }

    private static Translation of(HttpStatus status, Throwable e) {
        return new Translation(status, e.getMessage());
    }

    private static Translation internal() {
        return new Translation(HttpStatus.INTERNAL_SERVER_ERROR, INTERNAL_SERVER_ERROR);
    }
}
