package com.pfa.interviewai.bootstrap.config;

import com.google.cloud.firestore.Firestore;
import com.pfa.interviewai.adapter.out.ai.AiProviderRegistryImpl;
import com.pfa.interviewai.adapter.out.ai.claude.ClaudeAiProvider;
import com.pfa.interviewai.adapter.out.ai.claude.ClaudeClient;
import com.pfa.interviewai.adapter.out.ai.claude.ClaudeSettings;
import com.pfa.interviewai.adapter.out.ai.metrics.AiMetrics;
import com.pfa.interviewai.adapter.out.ai.ollama.OllamaAiProvider;
import com.pfa.interviewai.adapter.out.ai.ollama.OllamaClient;
import com.pfa.interviewai.adapter.out.ai.ollama.OllamaSettings;
import com.pfa.interviewai.adapter.out.firestore.FirestoreAnswerRepository;
import com.pfa.interviewai.adapter.out.firestore.FirestoreFactory;
import com.pfa.interviewai.adapter.out.firestore.FirestoreFeedbackRepository;
import com.pfa.interviewai.adapter.out.firestore.FirestoreSessionRepository;
import com.pfa.interviewai.adapter.out.firestore.FirestoreUserRepository;
import com.pfa.interviewai.adapter.out.pdf.PdfBoxCvTextExtractor;
import com.pfa.interviewai.adapter.out.security.BcryptPasswordHasher;
import com.pfa.interviewai.adapter.out.security.JjwtAccessTokenService;
import com.pfa.interviewai.application.port.out.AiProviderRegistry;
import com.pfa.interviewai.domain.model.ai.AiProviderName;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ResourceLoader;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.http.HttpClient;
import java.time.Clock;
import java.time.Duration;
import java.util.List;

/** Instanciation des adaptateurs sortants ; aucun d'eux ne dépend de Spring. */
@Configuration(proxyBeanMethods = false)
public class AdapterConfig {

    // Sécurité ---------------------------------------------------------------------------------

    @Bean
    JjwtAccessTokenService accessTokenService(InterviewProperties props, Clock clock) {
        var jwt = props.security().jwt();
        return new JjwtAccessTokenService(jwt.secret(), jwt.expiration(), clock);
    }

    @Bean
    BcryptPasswordHasher passwordHasher() {
        return new BcryptPasswordHasher();
    }

    // Firestore --------------------------------------------------------------------------------

    @Bean
    Firestore firestore(InterviewProperties props, ResourceLoader resources) {
        var firebase = props.firebase();
        return FirestoreFactory.create(firebase.projectId(), firebase.emulatorHost(), () -> {
            var resource = resources.getResource(firebase.credentialsPath());
            try {
                return resource.exists() ? resource.getInputStream() : null;
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
    }

    @Bean
    FirestoreUserRepository userRepository(Firestore firestore) {
        return new FirestoreUserRepository(firestore);
    }

    /** Implémente SessionRepository et QuestionRepository. */
    @Bean
    FirestoreSessionRepository sessionRepository(Firestore firestore) {
        return new FirestoreSessionRepository(firestore);
    }

    @Bean
    FirestoreAnswerRepository answerRepository(Firestore firestore) {
        return new FirestoreAnswerRepository(firestore);
    }

    @Bean
    FirestoreFeedbackRepository feedbackRepository(Firestore firestore) {
        return new FirestoreFeedbackRepository(firestore);
    }

    // PDF --------------------------------------------------------------------------------------

    @Bean
    PdfBoxCvTextExtractor cvTextExtractor() {
        return new PdfBoxCvTextExtractor();
    }

    // IA ---------------------------------------------------------------------------------------

    @Bean
    AiMetrics aiMetrics(MeterRegistry registry) {
        return new AiMetrics(registry);
    }

    @Bean
    ClaudeAiProvider claudeAiProvider(InterviewProperties props, AiMetrics metrics) {
        var claude = props.ai().claude();
        var settings = new ClaudeSettings(claude::apiKey, claude.model(), claude.maxTokens(), claude.timeout(),
                claude.url(), claude.version());
        return new ClaudeAiProvider(new ClaudeClient(settings, HttpClient.newHttpClient(), metrics), claude.model());
    }

    @Bean
    OllamaAiProvider ollamaAiProvider(InterviewProperties props, AiMetrics metrics) {
        var ollama = props.ai().ollama();
        var settings = new OllamaSettings(ollama.url(), ollama.model(),
                Duration.ofMillis(ollama.connectTimeoutMs()), Duration.ofMillis(ollama.readTimeoutMs()));
        return new OllamaAiProvider(new OllamaClient(settings, metrics), settings);
    }

    @Bean
    AiProviderRegistry aiProviderRegistry(ClaudeAiProvider claude, OllamaAiProvider ollama,
                                          InterviewProperties props) {
        return new AiProviderRegistryImpl(List.of(claude, ollama),
                AiProviderName.fromConfig(props.ai().defaultProvider()));
    }
}
