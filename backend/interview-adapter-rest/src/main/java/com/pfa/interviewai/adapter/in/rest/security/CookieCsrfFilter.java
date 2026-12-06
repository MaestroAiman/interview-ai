package com.pfa.interviewai.adapter.in.rest.security;

import com.pfa.interviewai.adapter.in.rest.security.JwtAuthenticationFilter.TokenSource;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Set;

/**
 * Protection CSRF (ADR-08) : une requête mutante authentifiée par le <b>cookie</b> doit porter
 * {@code X-Requested-With: XMLHttpRequest}, qu'un autre site ne peut pas ajouter sans CORS.
 * Les requêtes authentifiées par en-tête Bearer (Android) ne sont pas concernées.
 */
public class CookieCsrfFilter extends OncePerRequestFilter {

    static final String HEADER = "X-Requested-With";
    static final String EXPECTED = "XMLHttpRequest";
    static final String REJECTED_BODY = "{\"error\":\"Missing X-Requested-With header\"}";

    private static final Set<String> SAFE_METHODS = Set.of("GET", "HEAD", "OPTIONS", "TRACE");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        boolean cookieAuthenticated = request.getAttribute(JwtAuthenticationFilter.TOKEN_SOURCE) == TokenSource.COOKIE;
        if (cookieAuthenticated && !SAFE_METHODS.contains(request.getMethod())
                && !EXPECTED.equals(request.getHeader(HEADER))) {
            byte[] body = REJECTED_BODY.getBytes(StandardCharsets.UTF_8);
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setContentLength(body.length);
            response.getOutputStream().write(body);
            return;
        }
        chain.doFilter(request, response);
    }
}
