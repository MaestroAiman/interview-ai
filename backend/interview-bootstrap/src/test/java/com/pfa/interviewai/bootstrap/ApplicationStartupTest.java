package com.pfa.interviewai.bootstrap;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.core.env.Environment;
import com.pfa.interviewai.application.port.in.BenchmarkAiProvidersUseCase;
import com.pfa.interviewai.application.port.in.GetUserDashboardUseCase;
import com.pfa.interviewai.application.port.in.RegisterUserUseCase;
import com.pfa.interviewai.application.port.in.SubmitAdaptiveAnswerUseCase;
import com.pfa.interviewai.application.port.out.AiProviderRegistry;
import com.pfa.interviewai.domain.model.ai.AiProviderName;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "interview.security.jwt.secret=dGVzdC1zZWNyZXQtdGVzdC1zZWNyZXQtdGVzdC1zZWNyZXQ=",
        "interview.security.metrics-token=test-metrics-token",
        // Le client Firestore ne se connecte qu'au premier appel : aucun émulateur n'est requis ici.
        "interview.firebase.emulator-host=127.0.0.1:1"})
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

    @Autowired
    private ApplicationContext context;

    @Test
    void everyUseCaseIsWired() {
        assertThat(context.getBeansOfType(RegisterUserUseCase.class)).hasSize(1);
        assertThat(context.getBeansOfType(SubmitAdaptiveAnswerUseCase.class)).hasSize(1);
        assertThat(context.getBeansOfType(GetUserDashboardUseCase.class)).hasSize(1);
        assertThat(context.getBeansOfType(BenchmarkAiProvidersUseCase.class)).hasSize(1);
        assertThat(context.getBean(AiProviderRegistry.class).resolve(null).name()).isEqualTo(AiProviderName.OLLAMA);
    }

    @Test
    void startupFailsWithoutJwtSecret() {
        assertThatThrownBy(() -> new SpringApplicationBuilder(InterviewAiApplication.class)
                .web(WebApplicationType.NONE)
                .run("--interview.security.jwt.secret=", "--interview.security.metrics-token=x", "--interview.firebase.emulator-host=127.0.0.1:1").close())
                .hasStackTraceContaining("JWT_SECRET must be set");
    }

    @Test
    void startupFailsWithoutMetricsToken() {
        assertThatThrownBy(() -> new SpringApplicationBuilder(InterviewAiApplication.class)
                .web(WebApplicationType.NONE)
                .run("--interview.security.jwt.secret=abc", "--interview.security.metrics-token=", "--interview.firebase.emulator-host=127.0.0.1:1").close())
                .hasStackTraceContaining("METRICS_TOKEN must be set");
    }
}
