package com.pfa.interviewai.bootstrap;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "interview.security.jwt.secret=dGVzdC1zZWNyZXQtdGVzdC1zZWNyZXQtdGVzdC1zZWNyZXQ=",
        "interview.security.metrics-token=test-metrics-token"})
class ApplicationStartupTest {

    @Autowired
    private Environment environment;

    @Test
    void healthEndpointIsServedUnderTheLegacyContextPath() throws Exception {
        String port = environment.getProperty("local.server.port");
        HttpResponse<String> response = HttpClient.newHttpClient().send(
                HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/interview-ai/actuator/health"))
                        .build(),
                HttpResponse.BodyHandlers.ofString());

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("\"status\":\"UP\"");
    }

    @Test
    void startupFailsWithoutJwtSecret() {
        assertThatThrownBy(() -> new SpringApplicationBuilder(InterviewAiApplication.class)
                .web(WebApplicationType.NONE)
                .run("--interview.security.jwt.secret=", "--interview.security.metrics-token=x").close())
                .hasStackTraceContaining("JWT_SECRET must be set");
    }

    @Test
    void startupFailsWithoutMetricsToken() {
        assertThatThrownBy(() -> new SpringApplicationBuilder(InterviewAiApplication.class)
                .web(WebApplicationType.NONE)
                .run("--interview.security.jwt.secret=abc", "--interview.security.metrics-token=").close())
                .hasStackTraceContaining("METRICS_TOKEN must be set");
    }
}
