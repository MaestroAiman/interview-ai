package com.pfa.interviewai.adapter.out.ai;

import com.pfa.interviewai.adapter.out.ai.parsing.Json;
import com.pfa.interviewai.adapter.out.ai.parsing.JsonExtraction;
import com.pfa.interviewai.application.port.out.AiProvider;
import com.pfa.interviewai.domain.model.ai.AiProviderName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ParsingAndRegistryTest {

    @Test
    void extractJsonFindsFirstBalancedObject() {
        assertThat(JsonExtraction.extractJson("x {\"a\":\"}\",\"b\":{\"c\":1}} y {\"d\":2}"))
                .isEqualTo("{\"a\":\"}\",\"b\":{\"c\":1}}");
        assertThat(JsonExtraction.extractJson("{\"a\":\"\\\"}\"}")).isEqualTo("{\"a\":\"\\\"}\"}");
        assertThat(JsonExtraction.extractJson("no json")).isEqualTo("no json");
        assertThat(JsonExtraction.extractJson("{\"open\": 1")).isEqualTo("{\"open\": 1");
    }

    @Test
    void sanitizeAndStripFences() {
        assertThat(JsonExtraction.sanitize("```json\n{}\n```")).isEqualTo("{}");
        assertThat(JsonExtraction.stripCodeFences("```json\n{\"a\":1}\n```")).isEqualTo("{\"a\":1}");
        assertThat(JsonExtraction.stripCodeFences("{\"a\":1}")).isEqualTo("{\"a\":1}");
    }

    @Test
    void lenientReadsLikeJackson2() {
        var node = Json.parse("{\"n\":\"4.5\",\"bad\":\"x\",\"obj\":{},\"nul\":null,\"num\":3}");
        assertThat(Json.number(node.get("n"))).isEqualTo(4.5);
        assertThat(Json.number(node.get("bad"))).isZero();
        assertThat(Json.text(node.get("obj"))).isEmpty();
        assertThat(Json.text(node.get("nul"))).isEqualTo("null");
        assertThat(Json.text(node.get("num"))).isEqualTo("3");
        assertThatThrownBy(() -> Json.required(node, "missing")).isInstanceOf(IllegalArgumentException.class);
    }

    private static AiProvider stub(AiProviderName name) {
        return (AiProvider) Proxy.newProxyInstance(AiProvider.class.getClassLoader(), new Class<?>[]{AiProvider.class},
                (proxy, method, args) -> method.getName().equals("name") ? name : null);
    }

    @Test
    void registryResolvesRequestedOrDefault() {
        AiProvider claude = stub(AiProviderName.CLAUDE);
        AiProvider ollama = stub(AiProviderName.OLLAMA);
        var registry = new AiProviderRegistryImpl(List.of(claude, ollama), AiProviderName.OLLAMA);
        assertThat(registry.resolve(null)).isSameAs(ollama);
        assertThat(registry.resolve(AiProviderName.CLAUDE)).isSameAs(claude);
        assertThatThrownBy(() -> new AiProviderRegistryImpl(List.of(claude), AiProviderName.CLAUDE))
                .hasMessage("Missing AI provider: OLLAMA");
    }
}
