package com.pfa.interviewai.adapter.in.rest.ai;

import com.pfa.interviewai.domain.model.ai.AiProviderName;

/**
 * Fournisseur d'IA demandé par la requête (en-tête {@code X-AI-Provider}, envoyé par Android).
 * Résolu une seule fois par requête puis passé au cas d'usage (ADR-06, corrige A3).
 */
public final class AiProviderResolver {

    public static final String HEADER = "X-AI-Provider";

    private AiProviderResolver() {
    }

    /** @return claude ou ollama (casse indifférente), sinon null : le fournisseur de AI_PROVIDER s'applique */
    public static AiProviderName fromHeader(String headerValue) {
        return AiProviderName.tryParse(headerValue).orElse(null);
    }
}
