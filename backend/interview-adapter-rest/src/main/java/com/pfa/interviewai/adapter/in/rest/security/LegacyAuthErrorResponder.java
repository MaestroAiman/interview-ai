package com.pfa.interviewai.adapter.in.rest.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Statuts et corps d'erreur d'authentification identiques au legacy, chemin par chemin (MIGRATION_PLAN.md §6.4).
 * Un 401 déconnecte l'app Android : les endpoints admin répondent donc 403, même sans jeton (A12).
 */
public class LegacyAuthErrorResponder implements AuthenticationEntryPoint, AccessDeniedHandler {

    static final String PROFILE_BODY = "{\"error\":\"Unauthorized\"}";
    static final String CV_BODY = "{\"error\":\"Authentication required\"}";
    static final String BENCHMARK_BODY = "{\"error\":\"ADMIN role required\"}";

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException e)
            throws IOException {
        respond(request, response);
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException e)
            throws IOException {
        respond(request, response);
    }

    private static void respond(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        if (isUnder(path, "/api/admin")) {
            write(response, HttpServletResponse.SC_FORBIDDEN, null);
        } else if (isUnder(path, "/api/benchmark")) {
            write(response, HttpServletResponse.SC_FORBIDDEN, BENCHMARK_BODY);
        } else if (path.equals("/api/profile")) {
            write(response, HttpServletResponse.SC_UNAUTHORIZED, PROFILE_BODY);
        } else if (isUnder(path, "/api/cv")) {
            write(response, HttpServletResponse.SC_UNAUTHORIZED, CV_BODY);
        } else {
            write(response, HttpServletResponse.SC_UNAUTHORIZED, null);
        }
    }

    private static boolean isUnder(String path, String prefix) {
        return path.equals(prefix) || path.startsWith(prefix + "/");
    }

    private static void write(HttpServletResponse response, int status, String json) throws IOException {
        response.setStatus(status);
        if (json == null) {
            response.setContentLength(0);
            return;
        }
        byte[] body = json.getBytes(StandardCharsets.UTF_8);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setContentLength(body.length);
        response.getOutputStream().write(body);
    }
}
