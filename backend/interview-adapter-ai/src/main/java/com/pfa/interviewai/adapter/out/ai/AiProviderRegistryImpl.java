package com.pfa.interviewai.adapter.out.ai;

import com.pfa.interviewai.application.port.out.AiProvider;
import com.pfa.interviewai.application.port.out.AiProviderRegistry;
import com.pfa.interviewai.domain.model.ai.AiProviderName;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Résolution du fournisseur par requête (en-tête X-AI-Provider), sinon celui de AI_PROVIDER. */
public class AiProviderRegistryImpl implements AiProviderRegistry {

    private final Map<AiProviderName, AiProvider> providers = new EnumMap<>(AiProviderName.class);
    private final AiProviderName defaultName;

    public AiProviderRegistryImpl(List<AiProvider> providers, AiProviderName defaultName) {
        providers.forEach(p -> this.providers.put(p.name(), p));
        this.defaultName = defaultName;
        for (AiProviderName name : AiProviderName.values()) {
            if (!this.providers.containsKey(name)) {
                throw new IllegalArgumentException("Missing AI provider: " + name);
            }
        }
    }

    @Override
    public AiProvider resolve(AiProviderName requested) {
        return get(requested != null ? requested : defaultName);
    }

    @Override
    public AiProvider get(AiProviderName name) {
        return providers.get(name);
    }
}
