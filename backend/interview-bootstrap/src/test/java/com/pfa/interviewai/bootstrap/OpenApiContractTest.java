package com.pfa.interviewai.bootstrap;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Fige le contrat OpenAPI (ADR-15) dans {@code backend/docs/openapi.yaml}, source des types TypeScript du web.
 * Le fichier est (re)généré s'il est absent ou avec {@code -Dopenapi.update=true} ; sinon toute dérive fait
 * échouer le build, ce qui oblige à relire et versionner le changement de contrat.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "springdoc.api-docs.enabled=true",
        "springdoc.writer-with-order-by-keys=true",
        "interview.security.jwt.secret=dGVzdC1zZWNyZXQtdGVzdC1zZWNyZXQtdGVzdC1zZWNyZXQ=",
        "interview.security.metrics-token=test-metrics-token",
        "interview.firebase.emulator-host=127.0.0.1:1"})
class OpenApiContractTest {

    /** Exécuté depuis le module interview-bootstrap : la doc vit dans backend/docs. */
    private static final Path SPEC = Path.of("..", "docs", "openapi.yaml").toAbsolutePath().normalize();

    @LocalServerPort
    private int port;

    @Test
    void openApiSpecIsUpToDate() throws Exception {
        HttpResponse<String> response = HttpClient.newHttpClient().send(
                HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/interview-ai/v3/api-docs.yaml"))
                        .build(),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertThat(response.statusCode()).isEqualTo(200);

        String generated = normalize(response.body().replace("localhost:" + port, "localhost:8080"));
        if (Boolean.getBoolean("openapi.update") || !Files.exists(SPEC)) {
            Files.createDirectories(SPEC.getParent());
            Files.writeString(SPEC, generated, StandardCharsets.UTF_8);
            return;
        }
        assertThat(generated)
                .as("Contrat REST modifié : relancer avec -Dopenapi.update=true puis relire le diff de %s", SPEC)
                .isEqualTo(normalize(Files.readString(SPEC, StandardCharsets.UTF_8)));
    }

    private static String normalize(String yaml) {
        String lf = yaml.replace("\r\n", "\n");
        return lf.endsWith("\n") ? lf : lf + "\n";
    }
}
