package com.pfa.interviewai.adapter.in.rest.security;

import com.pfa.interviewai.adapter.in.rest.RestSettings;
import com.pfa.interviewai.application.port.out.AccessTokenVerifier;
import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;

/**
 * Spring Security sans état (ADR-05) : JWT par en-tête Bearer ou cookie, règles par chemin, réponses
 * d'erreur du legacy et contrôle CSRF par en-tête pour le cookie (ADR-08). Les chemins sont relatifs au
 * contexte {@code /interview-ai}.
 */
@Configuration(proxyBeanMethods = false)
@EnableWebSecurity
public class SecurityConfig {

    /** /api/metrics est public ici : le contrôleur vérifie lui-même le jeton statique ou le JWT ADMIN. */
    static final String[] PUBLIC = {
            "/api/auth/**", "/api/metrics", "/actuator/health", "/actuator/health/**",
            "/v3/api-docs", "/v3/api-docs/**", "/error"};

    static final String[] ADMIN = {"/api/admin/**", "/api/benchmark/**"};

    static final String[] AUTHENTICATED = {
            "/api/profile", "/api/sessions/**", "/api/session/answer", "/api/history/**", "/api/cv/**",
            "/api/health/**", "/api/dashboard", "/api/progress"};

    @Bean
    SecurityFilterChain apiSecurity(HttpSecurity http, AccessTokenVerifier verifier, RestSettings settings)
            throws Exception {
        LegacyAuthErrorResponder responder = new LegacyAuthErrorResponder();
        http
                // Remplacé par CookieCsrfFilter : aucun jeton CSRF à gérer côté web, rien à changer côté Android.
                .csrf(csrf -> csrf.disable())
                .httpBasic(basic -> basic.disable())
                .formLogin(form -> form.disable())
                .logout(logout -> logout.disable())
                .requestCache(cache -> cache.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint(responder)
                        .accessDeniedHandler(responder))
                .authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(PUBLIC).permitAll()
                        .requestMatchers(ADMIN).hasRole("ADMIN")
                        .requestMatchers(AUTHENTICATED).authenticated()
                        // Chemins inconnus : 404 comme le legacy (A6), et non 401 qui déconnecterait Android.
                        .anyRequest().permitAll())
                .addFilterBefore(new JwtAuthenticationFilter(verifier, settings.cookie().name()),
                        AnonymousAuthenticationFilter.class)
                .addFilterAfter(new CookieCsrfFilter(), AnonymousAuthenticationFilter.class);
        return http.build();
    }
}
