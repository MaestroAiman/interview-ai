package com.pfa.interviewai.adapter.in.rest;

import com.pfa.interviewai.application.port.out.AccessTokenVerifier;
import com.pfa.interviewai.application.port.out.AccessTokenVerifier.AuthenticatedUser;
import io.micrometer.prometheusmetrics.PrometheusConfig;
import io.micrometer.prometheusmetrics.PrometheusMeterRegistry;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

import java.util.Map;
import java.util.Optional;

/** Application de test de l'adaptateur seul : cas d'usage simulés, jetons fictifs. */
@SpringBootApplication(excludeName = "org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration")
public class RestTestApplication {

    public static final String USER_TOKEN = "user-token";
    public static final String ADMIN_TOKEN = "admin-token";
    public static final String METRICS_TOKEN = "metrics-secret";
    public static final AuthenticatedUser USER = new AuthenticatedUser("u-1", "ana@x.io", "USER");
    public static final AuthenticatedUser ADMIN = new AuthenticatedUser("a-1", "root@x.io", "ADMIN");

    @Bean
    RestSettings restSettings() {
        return new RestSettings(new RestSettings.Cookie("interview_jwt", "/interview-ai", "Strict", false, 86400),
                METRICS_TOKEN);
    }

    @Bean
    AccessTokenVerifier accessTokenVerifier() {
        Map<String, AuthenticatedUser> known = Map.of(USER_TOKEN, USER, ADMIN_TOKEN, ADMIN);
        return token -> Optional.ofNullable(known.get(token));
    }

    @Bean
    PrometheusMeterRegistry prometheusMeterRegistry() {
        return new PrometheusMeterRegistry(PrometheusConfig.DEFAULT);
    }
}
