package com.pfa.interviewai.adapter.in.rest.controller;

import com.pfa.interviewai.adapter.in.rest.dto.BenchmarkResultResponse;
import com.pfa.interviewai.adapter.in.rest.mapper.JsonMapper;
import com.pfa.interviewai.application.port.in.BenchmarkAiProvidersUseCase;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Comparaison Claude / Ollama (endpoint 23), ADMIN uniquement (403 {"error":"ADMIN role required"} sinon). */
@RestController
@RequestMapping("/api/benchmark")
class BenchmarkController {

    private final BenchmarkAiProvidersUseCase benchmark;

    BenchmarkController(BenchmarkAiProvidersUseCase benchmark) {
        this.benchmark = benchmark;
    }

    @GetMapping("/ai")
    BenchmarkResultResponse ai(@RequestParam(value = "operation", required = false) String operation) {
        return JsonMapper.benchmark(benchmark.benchmark(operation));
    }
}
