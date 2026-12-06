package com.pfa.interviewai.application.port.in;

public interface BenchmarkAiProvidersUseCase {

    BenchmarkResult benchmark(String operation);

    record BenchmarkResult(String operation, String prompt, ProviderResult claude, ProviderResult ollama) {
    }

    record ProviderResult(String provider, long latencyMs, String response, String status, String error) {
    }
}
