package com.pfa.interviewai.adapter.in.rest.controller;

import com.pfa.interviewai.adapter.in.rest.dto.ProgressResponse;
import com.pfa.interviewai.adapter.in.rest.dto.UserDashboardResponse;
import com.pfa.interviewai.adapter.in.rest.mapper.JsonMapper;
import com.pfa.interviewai.application.port.in.GetProgressUseCase;
import com.pfa.interviewai.application.port.in.GetUserDashboardUseCase;
import com.pfa.interviewai.application.port.out.AccessTokenVerifier.AuthenticatedUser;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.DateTimeException;
import java.time.ZoneId;

/** Endpoints ajoutés pour le web (W1, W2), ignorés par Android. */
@RestController
@RequestMapping("/api")
class WebDashboardController {

    static final ZoneId DEFAULT_ZONE = ZoneId.of("Europe/Paris");

    private final GetUserDashboardUseCase dashboard;
    private final GetProgressUseCase progress;

    WebDashboardController(GetUserDashboardUseCase dashboard, GetProgressUseCase progress) {
        this.dashboard = dashboard;
        this.progress = progress;
    }

    /** tz : fuseau du navigateur pour le streak (A8) ; absent ou invalide, Europe/Paris. */
    @GetMapping("/dashboard")
    UserDashboardResponse dashboard(@AuthenticationPrincipal AuthenticatedUser user,
                                    @RequestParam(value = "tz", required = false) String tz) {
        return JsonMapper.dashboard(dashboard.getDashboard(user.userId(), zone(tz)));
    }

    @GetMapping("/progress")
    ProgressResponse progress(@AuthenticationPrincipal AuthenticatedUser user) {
        return JsonMapper.progress(progress.getProgress(user.userId()));
    }

    static ZoneId zone(String tz) {
        if (tz == null || tz.isBlank()) {
            return DEFAULT_ZONE;
        }
        try {
            return ZoneId.of(tz.trim());
        } catch (DateTimeException e) {
            return DEFAULT_ZONE;
        }
    }
}
