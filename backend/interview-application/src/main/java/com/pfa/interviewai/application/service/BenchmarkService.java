package com.pfa.interviewai.application.service;

import com.pfa.interviewai.application.port.in.BenchmarkAiProvidersUseCase;
import com.pfa.interviewai.application.port.out.AiProvider;
import com.pfa.interviewai.application.port.out.AiProviderRegistry;
import com.pfa.interviewai.domain.model.ai.AiProviderName;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

/** Compare Claude et Ollama sur la même génération de questions, en parallèle (endpoint 23). */
public class BenchmarkService implements BenchmarkAiProvidersUseCase {

    static final String TYPE = "TECHNICAL";
    static final String POSITION = "Software Engineer";
    static final String DIFFICULTY = "MID";
    static final int COUNT = 3;
    static final int MAX_RESPONSE = 1000;

    private final AiProviderRegistry ai;
    private final Executor aiExecutor;

    public BenchmarkService(AiProviderRegistry ai, Executor aiExecutor) {
        this.ai = ai;
        this.aiExecutor = aiExecutor;
    }

    @Override
    public BenchmarkResult benchmark(String operation) {
        String op = operation == null || operation.isBlank() ? "generateQuestions" : operation;
        CompletableFuture<ProviderResult> claude = CompletableFuture.supplyAsync(
                () -> run(ai.get(AiProviderName.CLAUDE)), aiExecutor);
        CompletableFuture<ProviderResult> ollama = CompletableFuture.supplyAsync(
                () -> run(ai.get(AiProviderName.OLLAMA)), aiExecutor);
        String prompt = TYPE + " | " + POSITION + " | " + DIFFICULTY + " | count=" + COUNT;
        return new BenchmarkResult(op, prompt, claude.join(), ollama.join());
    }

    private static ProviderResult run(AiProvider provider) {
        String name = provider.name().id();
        long start = System.nanoTime();
        try {
            List<String> questions = provider.generateQuestions(TYPE, POSITION, DIFFICULTY, COUNT);
            String raw = questions.toString();
            String truncated = raw.length() > MAX_RESPONSE ? raw.substring(0, MAX_RESPONSE) + "..." : raw;
            return new ProviderResult(name, elapsedMs(start), truncated, "success", null);
        } catch (RuntimeException e) {
            return new ProviderResult(name, elapsedMs(start), null, "error", e.getMessage());
        }
    }

    private static long elapsedMs(long startNanos) {
        return (System.nanoTime() - startNanos) / 1_000_000;
    }
}
