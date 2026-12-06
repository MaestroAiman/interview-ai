package com.pfa.interviewai.application.service;

import com.pfa.interviewai.application.port.in.CheckAiHealthUseCase;
import com.pfa.interviewai.application.port.out.AiProvider;
import com.pfa.interviewai.application.port.out.AiProviderRegistry;
import com.pfa.interviewai.domain.exception.AiNotConfiguredException;
import com.pfa.interviewai.domain.model.ai.AiProviderName;

/** Contrôle de santé du fournisseur d'IA (endpoint 14), messages identiques au legacy. */
public class AiHealthService implements CheckAiHealthUseCase {

    static final String OLLAMA_HINT = "Make sure Ollama is running: ollama serve";
    static final String NOT_CONFIGURED = "ANTHROPIC_API_KEY non configuré sur le serveur";

    private final AiProviderRegistry ai;

    public AiHealthService(AiProviderRegistry ai) {
        this.ai = ai;
    }

    @Override
    public AiHealth check(AiProviderName requested) {
        AiProvider provider = ai.resolve(requested);
        String name = provider.name().id();
        boolean ollama = provider.name() == AiProviderName.OLLAMA;
        long start = System.nanoTime();
        try {
            if (provider.ping()) {
                return health(provider, "ok", name + " API is reachable", start);
            }
            return health(provider, "unreachable",
                    ollama ? OLLAMA_HINT : "Claude API ping returned unexpected response", start);
        } catch (AiNotConfiguredException e) {
            return health(provider, "unreachable", NOT_CONFIGURED, start);
        } catch (RuntimeException e) {
            return health(provider, "unreachable",
                    ollama ? OLLAMA_HINT : "Claude API indisponible: " + e.getMessage(), start);
        }
    }

    private static AiHealth health(AiProvider provider, String status, String message, long startNanos) {
        long latencyMs = (System.nanoTime() - startNanos) / 1_000_000;
        return new AiHealth(provider.name().id(), status, message, latencyMs, provider.model(),
                provider.endpointUrl());
    }
}
