package com.pfa.interviewai.rest;

import jakarta.ws.rs.core.Response;

import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Logs the full exception server-side and returns a generic message to the
 * client, so unexpected failures (Firestore errors, NPEs, provider errors)
 * never leak internal details through a 500 response body.
 */
final class RestErrors {

    private RestErrors() {
    }

    static Response internalError(Logger log, String context, Exception e) {
        log.log(Level.SEVERE, context, e);
        return Response.serverError()
            .entity(Map.of("error", "Internal server error")).build();
    }
}
