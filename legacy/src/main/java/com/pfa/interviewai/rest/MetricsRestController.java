package com.pfa.interviewai.rest;

import com.pfa.interviewai.config.AppConfig;
import com.pfa.interviewai.security.JwtUtil;
import io.prometheus.client.CollectorRegistry;
import io.prometheus.client.exporter.common.TextFormat;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.core.Response;

import java.io.IOException;
import java.io.StringWriter;

/**
 * Exposes Prometheus metrics at GET /api/metrics.
 * Scraped by Prometheus at http://app:8080/interview-ai/api/metrics using the
 * static METRICS_TOKEN bearer token; an ADMIN JWT is also accepted so a human
 * can inspect the endpoint from a browser/API client.
 */
@Path("/metrics")
@RequestScoped
public class MetricsRestController {

    @Inject private AppConfig appConfig;
    @Inject private JwtUtil jwtUtil;

    @GET
    public Response metrics(@HeaderParam("Authorization") String authHeader) throws IOException {
        if (!isAuthorized(authHeader))
            return Response.status(Response.Status.UNAUTHORIZED).build();

        StringWriter writer = new StringWriter();
        TextFormat.write004(writer,
            CollectorRegistry.defaultRegistry.metricFamilySamples());
        return Response.ok(writer.toString())
            .header("Content-Type", TextFormat.CONTENT_TYPE_004)
            .build();
    }

    private boolean isAuthorized(String authHeader) {
        String token = resolveToken(authHeader);
        if (token == null) return false;
        if (token.equals(appConfig.getMetricsToken())) return true;
        return jwtUtil.isTokenValid(token) && "ADMIN".equals(jwtUtil.extractRole(token));
    }

    private String resolveToken(String header) {
        return (header != null && header.startsWith("Bearer ")) ? header.substring(7) : null;
    }
}
