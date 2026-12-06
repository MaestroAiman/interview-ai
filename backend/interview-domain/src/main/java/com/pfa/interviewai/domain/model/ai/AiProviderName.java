package com.pfa.interviewai.domain.model.ai;

import java.util.Locale;
import java.util.Optional;

public enum AiProviderName {
    CLAUDE, OLLAMA;

    /** En-tête X-AI-Provider : seules « claude » et « ollama » (casse indifférente) sont reconnues. */
    public static Optional<AiProviderName> tryParse(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        String value = raw.trim().toUpperCase(Locale.ROOT);
        for (AiProviderName name : values()) {
            if (name.name().equals(value)) {
                return Optional.of(name);
            }
        }
        return Optional.empty();
    }

    /** Variable AI_PROVIDER : valeur inconnue ou absente, repli sur OLLAMA comme le legacy. */
    public static AiProviderName fromConfig(String raw) {
        return tryParse(raw).orElse(OLLAMA);
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
