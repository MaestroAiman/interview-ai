package com.pfa.interviewai.domain.model;

import com.pfa.interviewai.domain.model.ai.AiProviderName;
import com.pfa.interviewai.domain.model.user.Role;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ValueParsingTest {

    @Test
    void roleNormalization() {
        assertThat(Role.normalize(" admin ")).isEqualTo(Role.ADMIN);
        assertThat(Role.normalize(null)).isEqualTo(Role.USER);
        assertThat(Role.normalize("manager")).isEqualTo(Role.USER);
    }

    @Test
    void providerHeaderIsStrictButConfigFallsBackToOllama() {
        assertThat(AiProviderName.tryParse("Claude")).contains(AiProviderName.CLAUDE);
        assertThat(AiProviderName.tryParse("gpt")).isEmpty();
        assertThat(AiProviderName.tryParse(null)).isEmpty();
        assertThat(AiProviderName.fromConfig("gpt")).isEqualTo(AiProviderName.OLLAMA);
        assertThat(AiProviderName.fromConfig("claude")).isEqualTo(AiProviderName.CLAUDE);
        assertThat(AiProviderName.CLAUDE.id()).isEqualTo("claude");
    }
}
