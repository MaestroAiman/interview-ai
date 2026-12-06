package com.pfa.interviewai.adapter.out.ai;

import com.pfa.interviewai.adapter.out.ai.prompt.ClaudePrompts;
import com.pfa.interviewai.adapter.out.ai.prompt.OllamaPrompts;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Les instantanés de src/test/resources/legacy-prompts ont été extraits mécaniquement des blocs de texte
 * de legacy/…/ClaudeAIService.java et OllamaAIService.java : les prompts doivent leur être identiques.
 */
class PromptParityTest {

    private static String snapshot(String provider, String name) throws IOException {
        try (InputStream in = PromptParityTest.class.getResourceAsStream(
                "/legacy-prompts/" + provider + "/" + name + ".txt")) {
            assertThat(in).as("instantané %s/%s", provider, name).isNotNull();
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static Object constant(Class<?> type, String name) throws ReflectiveOperationException {
        return type.getField(name).get(null);
    }

    @ParameterizedTest
    @ValueSource(strings = {"GENERATE_QUESTIONS", "ANALYZE_ANSWER", "ADAPTIVE_QUESTION", "ANALYZE_ANSWER_DETAILED",
            "DETAILED_FEEDBACK", "SESSION_SUMMARY", "ANALYZE_CV"})
    void promptsAreIdenticalToTheLegacy(String name) throws Exception {
        assertThat(constant(ClaudePrompts.class, name)).isEqualTo(snapshot("claude", name));
        assertThat(constant(OllamaPrompts.class, name)).isEqualTo(snapshot("ollama", name));
    }
}
