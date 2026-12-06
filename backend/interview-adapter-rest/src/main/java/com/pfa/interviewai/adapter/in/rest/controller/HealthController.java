package com.pfa.interviewai.adapter.in.rest.controller;

import com.pfa.interviewai.adapter.in.rest.ai.AiProviderResolver;
import com.pfa.interviewai.adapter.in.rest.dto.HealthStatusResponse;
import com.pfa.interviewai.adapter.in.rest.mapper.JsonMapper;
import com.pfa.interviewai.application.port.in.CheckAiHealthUseCase;
import com.pfa.interviewai.application.port.in.CheckAiHealthUseCase.AiHealth;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Santé du fournisseur d'IA (endpoint 14) : 200 si joignable, 503 avec le même corps sinon. */
@RestController
@RequestMapping("/api/health")
class HealthController {

    private final CheckAiHealthUseCase health;

    HealthController(CheckAiHealthUseCase health) {
        this.health = health;
    }

    @GetMapping("/ai")
    ResponseEntity<HealthStatusResponse> ai(
            @RequestHeader(value = AiProviderResolver.HEADER, required = false) String provider) {
        AiHealth result = health.check(AiProviderResolver.fromHeader(provider));
        HttpStatus status = result.reachable() ? HttpStatus.OK : HttpStatus.SERVICE_UNAVAILABLE;
        return ResponseEntity.status(status).body(JsonMapper.health(result));
    }
}
