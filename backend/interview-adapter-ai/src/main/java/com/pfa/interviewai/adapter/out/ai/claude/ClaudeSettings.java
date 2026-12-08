package com.pfa.interviewai.adapter.out.ai.claude;

import java.time.Duration;
import java.util.function.Supplier;

/** apiKey est résolue à chaque appel : son absence n'empêche pas le démarrage (comme le legacy). */
public record ClaudeSettings(Supplier<String> apiKey, String model, int maxTokens, Duration timeout, String url,
                             String version) {
}
