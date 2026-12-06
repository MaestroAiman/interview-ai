package com.pfa.interviewai.application.port.out;

import com.pfa.interviewai.domain.model.ai.AiProviderName;

public interface AiProviderRegistry {

    /** @param requested fournisseur demandé par la requête, ou null pour celui de la configuration */
    AiProvider resolve(AiProviderName requested);

    AiProvider get(AiProviderName name);
}
