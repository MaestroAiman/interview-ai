package com.pfa.interviewai.bootstrap.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * Configuration de l'application (préfixe {@code interview}), alimentée par les mêmes variables
 * d'environnement que le legacy. Le démarrage échoue si JWT_SECRET ou METRICS_TOKEN manquent.
 */
@Validated
@ConfigurationProperties("interview")
public record InterviewProperties(@Valid @NotNull Ai ai, @Valid @NotNull Security security,
                                  @Valid @NotNull Firebase firebase) {

    public record Ai(@NotBlank String defaultProvider, @Min(1) int executorPoolSize,
                     @Valid @NotNull Claude claude, @Valid @NotNull Ollama ollama) {
    }

    /** apiKey peut être vide : Claude est alors signalé « non configuré » par le contrôle de santé. */
    public record Claude(String apiKey, @NotBlank String model, @Min(1) int maxTokens, @NotNull Duration timeout,
                         @NotBlank String url, @NotBlank String version) {
    }

    public record Ollama(@NotBlank String url, @NotBlank String model, @Min(1) int connectTimeoutMs,
                         @Min(1) int readTimeoutMs) {
    }

    public record Security(@Valid @NotNull Jwt jwt,
                           @NotBlank(message = "METRICS_TOKEN must be set") String metricsToken,
                           @Valid @NotNull Cookie cookie) {
    }

    /** secret : clé HMAC encodée en Base64, identique à celle du legacy pour que les jetons restent valides. */
    public record Jwt(@NotBlank(message = "JWT_SECRET must be set") String secret, @NotNull Duration expiration) {
    }

    public record Cookie(@NotBlank String name, @NotBlank String path, @NotBlank String sameSite, boolean secure,
                         @Min(0) long maxAge) {
    }

    /** emulatorHost (FIRESTORE_EMULATOR_HOST) : si défini, l'émulateur remplace le compte de service. */
    public record Firebase(@NotBlank String projectId, @NotBlank String credentialsPath, String emulatorHost) {
    }
}
