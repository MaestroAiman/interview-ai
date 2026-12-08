package com.pfa.interviewai.adapter.in.rest.security;

import com.pfa.interviewai.application.port.out.AccessTokenVerifier;
import com.pfa.interviewai.application.port.out.AccessTokenVerifier.AuthenticatedUser;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * Authentifie la requête à partir du JWT : en-tête {@code Authorization: Bearer} (Android) s'il est présent,
 * sinon cookie {@code interview_jwt} (web). Un jeton absent ou invalide laisse la requête anonyme : ce sont
 * les règles d'accès qui décident ensuite du 401 ou du 403 (ADR-05).
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    /** Attribut de requête : d'où vient le jeton accepté ({@link TokenSource}). */
    public static final String TOKEN_SOURCE = JwtAuthenticationFilter.class.getName() + ".source";

    public enum TokenSource { HEADER, COOKIE }

    private final AccessTokenVerifier verifier;
    private final String cookieName;
    private final SecurityContextHolderStrategy contexts = SecurityContextHolder.getContextHolderStrategy();

    public JwtAuthenticationFilter(AccessTokenVerifier verifier, String cookieName) {
        this.verifier = verifier;
        this.cookieName = cookieName;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String bearer = BearerToken.from(request.getHeader(HttpHeaders.AUTHORIZATION));
        TokenSource source = bearer != null ? TokenSource.HEADER : TokenSource.COOKIE;
        String token = bearer != null ? bearer : cookieValue(request);

        if (token != null && !token.isBlank()) {
            verifier.verify(token).ifPresent(user -> {
                SecurityContext context = contexts.createEmptyContext();
                context.setAuthentication(authentication(user));
                contexts.setContext(context);
                request.setAttribute(TOKEN_SOURCE, source);
            });
        }
        chain.doFilter(request, response);
    }

    private static UsernamePasswordAuthenticationToken authentication(AuthenticatedUser user) {
        List<org.springframework.security.core.GrantedAuthority> authorities = user.role() == null
                ? List.of()
                : AuthorityUtils.createAuthorityList("ROLE_" + user.role());
        return UsernamePasswordAuthenticationToken.authenticated(user, null, authorities);
    }

    private String cookieValue(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if (cookieName.equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }
}
