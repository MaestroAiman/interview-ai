package com.pfa.interviewai.adapter.out.ai.ollama;

import java.time.Duration;

public record OllamaSettings(String url, String model, Duration connectTimeout, Duration readTimeout) {
}
