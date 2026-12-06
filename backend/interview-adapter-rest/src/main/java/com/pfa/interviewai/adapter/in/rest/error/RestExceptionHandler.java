package com.pfa.interviewai.adapter.in.rest.error;

import com.pfa.interviewai.adapter.in.rest.error.LegacyErrorTranslator.Translation;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.HandlerMapping;

import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;

/**
 * Exception → statut HTTP et {@code {"error": message}}, selon le {@link ErrorProfile} de l'endpoint.
 * Les détails d'une erreur 500 sont journalisés côté serveur, jamais renvoyés au client.
 */
@RestControllerAdvice
public class RestExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(RestExceptionHandler.class);

    static final String FILE_TOO_LARGE = "File too large. Maximum allowed size is 5 MB";
    static final String MALFORMED_JSON = "Malformed JSON request";

    /** Au-delà de la limite multipart du serveur (10 Mo) : même message que la règle des 5 Mo du legacy. */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ResponseEntity<ErrorBody> uploadTooLarge() {
        return body(HttpStatus.BAD_REQUEST, FILE_TOO_LARGE);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ErrorBody> malformedJson(HttpMessageNotReadableException e) {
        log.debug("Unreadable request body: {}", e.getMessage());
        return body(HttpStatus.BAD_REQUEST, MALFORMED_JSON);
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ErrorBody> handle(Exception e, HttpServletRequest request) {
        if (e instanceof ErrorResponse framework) {
            // Erreurs de Spring MVC (404, 405, 415…) : on garde leur statut.
            HttpStatus status = HttpStatus.valueOf(framework.getStatusCode().value());
            return body(status, status.getReasonPhrase());
        }
        Throwable cause = unwrap(e);
        ErrorProfile profile = profileOf(request);
        Translation t = LegacyErrorTranslator.translate(profile, cause);
        if (t.status().is5xxServerError()) {
            if (t.status() == HttpStatus.INTERNAL_SERVER_ERROR) {
                log.error("{} {} failed", request.getMethod(), request.getRequestURI(), cause);
            } else {
                log.warn("{} {} failed: {}", request.getMethod(), request.getRequestURI(), cause.getMessage());
            }
        }
        return body(t.status(), t.message());
    }

    private static ErrorProfile profileOf(HttpServletRequest request) {
        if (request.getAttribute(HandlerMapping.BEST_MATCHING_HANDLER_ATTRIBUTE) instanceof HandlerMethod handler) {
            LegacyErrors onMethod = AnnotatedElementUtils.findMergedAnnotation(handler.getMethod(), LegacyErrors.class);
            if (onMethod != null) {
                return onMethod.value();
            }
            LegacyErrors onType = AnnotatedElementUtils.findMergedAnnotation(handler.getBeanType(), LegacyErrors.class);
            if (onType != null) {
                return onType.value();
            }
        }
        return ErrorProfile.DEFAULT;
    }

    private static Throwable unwrap(Throwable e) {
        Throwable current = e;
        while ((current instanceof CompletionException || current instanceof ExecutionException)
                && current.getCause() != null) {
            current = current.getCause();
        }
        return current;
    }

    static ResponseEntity<ErrorBody> body(HttpStatus status, String message) {
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON).body(new ErrorBody(message));
    }
}
