package com.pfa.interviewai.adapter.out.ai.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;

import java.time.Duration;
import java.util.Arrays;
import java.util.function.Supplier;

/**
 * Métriques des appels d'IA, mêmes noms et seaux que le legacy une fois exportées en Prometheus :
 * ai_request_duration_seconds, ai_requests_total, ai_prompt_length_chars.
 */
public class AiMetrics {

    private static final Duration[] LATENCY_BUCKETS = Arrays.stream(new double[]{0.5, 1, 2, 5, 10, 20, 30, 60, 120})
            .mapToObj(s -> Duration.ofMillis((long) (s * 1000)))
            .toArray(Duration[]::new);
    private static final double[] PROMPT_BUCKETS = {100, 250, 500, 1000, 2000, 4000, 8000, 12000};

    private final MeterRegistry registry;

    public AiMetrics(MeterRegistry registry) {
        this.registry = registry;
    }

    /** Mesure un appel : longueur du prompt, durée, et compteur success/error. */
    public <T> T record(String provider, String operation, int promptLength, Supplier<T> call) {
        DistributionSummary.builder("ai.prompt.length")
                .description("Character length of the user prompt sent to AI")
                .baseUnit("chars")
                .tags("provider", provider, "operation", operation)
                .serviceLevelObjectives(PROMPT_BUCKETS)
                .register(registry)
                .record(promptLength);
        Timer timer = Timer.builder("ai.request.duration")
                .description("AI provider HTTP call duration in seconds")
                .tags("provider", provider, "operation", operation)
                .serviceLevelObjectives(LATENCY_BUCKETS)
                .register(registry);
        Timer.Sample sample = Timer.start(registry);
        try {
            T result = call.get();
            count(provider, operation, "success");
            return result;
        } catch (RuntimeException e) {
            count(provider, operation, "error");
            throw e;
        } finally {
            sample.stop(timer);
        }
    }

    private void count(String provider, String operation, String status) {
        Counter.builder("ai.requests")
                .description("Total AI provider HTTP calls")
                .tags("provider", provider, "operation", operation, "status", status)
                .register(registry)
                .increment();
    }
}
