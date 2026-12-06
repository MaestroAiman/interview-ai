package com.pfa.interviewai.adapter.in.rest.controller;

import com.pfa.interviewai.adapter.in.rest.RestSettings;
import com.pfa.interviewai.adapter.in.rest.security.BearerToken;
import com.pfa.interviewai.application.port.out.AccessTokenVerifier;
import com.pfa.interviewai.application.port.out.AccessTokenVerifier.AuthenticatedUser;
import io.micrometer.prometheusmetrics.PrometheusMeterRegistry;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Export Prometheus (endpoint 24, ADR-10) : Bearer égal à METRICS_TOKEN (scrape Prometheus) ou JWT ADMIN,
 * lus dans l'en-tête seulement, comme le legacy ; 401 sans corps sinon.
 */
@RestController
@RequestMapping("/api/metrics")
class MetricsController {

    static final String CONTENT_TYPE_004 = "text/plain; version=0.0.4; charset=utf-8";

    private final PrometheusMeterRegistry registry;
    private final AccessTokenVerifier tokens;
    private final byte[] metricsToken;

    MetricsController(PrometheusMeterRegistry registry, AccessTokenVerifier tokens, RestSettings settings) {
        this.registry = registry;
        this.tokens = tokens;
        this.metricsToken = settings.metricsToken().getBytes(StandardCharsets.UTF_8);
    }

    @GetMapping
    ResponseEntity<String> scrape(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth) {
        if (!authorized(BearerToken.from(auth))) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).contentLength(0).build();
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_TYPE, CONTENT_TYPE_004)
                .body(registry.scrape());
    }

    private boolean authorized(String token) {
        if (token == null || token.isEmpty()) {
            return false;
        }
        if (MessageDigest.isEqual(metricsToken, token.getBytes(StandardCharsets.UTF_8))) {
            return true;
        }
        return tokens.verify(token).map(AuthenticatedUser::isAdmin).orElse(false);
    }
}
