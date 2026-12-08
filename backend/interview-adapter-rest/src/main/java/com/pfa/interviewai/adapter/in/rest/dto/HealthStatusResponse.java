package com.pfa.interviewai.adapter.in.rest.dto;

/** État du fournisseur d'IA ; status vaut « ok » ou « unreachable », url est null pour Claude. */
public record HealthStatusResponse(String provider, String status, String message, long latencyMs, String model,
                                   String url) {
}
