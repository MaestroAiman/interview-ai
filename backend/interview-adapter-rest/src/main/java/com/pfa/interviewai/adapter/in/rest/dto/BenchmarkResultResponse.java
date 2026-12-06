package com.pfa.interviewai.adapter.in.rest.dto;

public record BenchmarkResultResponse(String operation, String prompt, ProviderResult claude, ProviderResult ollama) {

    /** status « success » ou « error » ; response tronquée à 1000 caractères. */
    public record ProviderResult(String provider, long latencyMs, String response, String status, String error) {
    }
}
