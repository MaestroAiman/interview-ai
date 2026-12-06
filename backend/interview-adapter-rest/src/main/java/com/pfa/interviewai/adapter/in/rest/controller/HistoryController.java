package com.pfa.interviewai.adapter.in.rest.controller;

import com.pfa.interviewai.adapter.in.rest.dto.HistoryDetailsResponse;
import com.pfa.interviewai.adapter.in.rest.dto.HistoryPageResponse;
import com.pfa.interviewai.adapter.in.rest.error.ErrorProfile;
import com.pfa.interviewai.adapter.in.rest.error.LegacyErrors;
import com.pfa.interviewai.adapter.in.rest.mapper.JsonMapper;
import com.pfa.interviewai.application.port.in.GetHistoryPageUseCase;
import com.pfa.interviewai.application.port.in.GetSessionDetailsUseCase;
import com.pfa.interviewai.application.port.in.GetSessionDetailsUseCase.Requester;
import com.pfa.interviewai.application.port.out.AccessTokenVerifier.AuthenticatedUser;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Endpoints 11 et 12. Un ADMIN voit le détail de toutes les sessions. */
@RestController
@RequestMapping("/api/history")
class HistoryController {

    static final int DEFAULT_SIZE = 10;
    static final int MAX_SIZE = 100;

    private final GetHistoryPageUseCase history;
    private final GetSessionDetailsUseCase details;

    HistoryController(GetHistoryPageUseCase history, GetSessionDetailsUseCase details) {
        this.history = history;
        this.details = details;
    }

    /** size hors de [1, 100] ramené à 10, page négative ramenée à 0 (comme le legacy). */
    @GetMapping
    HistoryPageResponse page(@AuthenticationPrincipal AuthenticatedUser user,
                             @RequestParam(value = "page", required = false) String pageParam,
                             @RequestParam(value = "size", required = false) String sizeParam) {
        int page = Math.max(0, Requests.intParam(pageParam, 0));
        int size = Requests.intParam(sizeParam, DEFAULT_SIZE);
        if (size < 1 || size > MAX_SIZE) {
            size = DEFAULT_SIZE;
        }
        return JsonMapper.historyPage(history.getPage(user.userId(), page, size));
    }

    @GetMapping("/{id}/details")
    @LegacyErrors(ErrorProfile.SESSION_READ)
    HistoryDetailsResponse details(@AuthenticationPrincipal AuthenticatedUser user,
                                   @PathVariable("id") String sessionId) {
        return JsonMapper.details(details.getDetails(new Requester(user.userId(), user.isAdmin()), sessionId));
    }
}
