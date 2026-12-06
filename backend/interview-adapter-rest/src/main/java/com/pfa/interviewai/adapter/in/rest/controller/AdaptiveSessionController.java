package com.pfa.interviewai.adapter.in.rest.controller;

import com.pfa.interviewai.adapter.in.rest.ai.AiProviderResolver;
import com.pfa.interviewai.adapter.in.rest.dto.AnswerFeedbackResponse;
import com.pfa.interviewai.adapter.in.rest.dto.SessionStateResponse;
import com.pfa.interviewai.adapter.in.rest.dto.SessionSummaryJson;
import com.pfa.interviewai.adapter.in.rest.dto.StartSessionRequest;
import com.pfa.interviewai.adapter.in.rest.dto.StartSessionResponse;
import com.pfa.interviewai.adapter.in.rest.dto.SubmitAnswerRequest;
import com.pfa.interviewai.adapter.in.rest.error.ApiException;
import com.pfa.interviewai.adapter.in.rest.error.ErrorProfile;
import com.pfa.interviewai.adapter.in.rest.error.LegacyErrors;
import com.pfa.interviewai.adapter.in.rest.mapper.JsonMapper;
import com.pfa.interviewai.application.port.in.EndSessionUseCase;
import com.pfa.interviewai.application.port.in.GetSessionStateUseCase;
import com.pfa.interviewai.application.port.in.StartAdaptiveSessionUseCase;
import com.pfa.interviewai.application.port.in.StartAdaptiveSessionUseCase.StartSessionCommand;
import com.pfa.interviewai.application.port.in.StartAdaptiveSessionUseCase.StartedSession;
import com.pfa.interviewai.application.port.in.SubmitAdaptiveAnswerUseCase;
import com.pfa.interviewai.application.port.in.SubmitAdaptiveAnswerUseCase.AnswerOutcome;
import com.pfa.interviewai.application.port.in.SubmitAdaptiveAnswerUseCase.SubmitAnswerCommand;
import com.pfa.interviewai.application.port.out.AccessTokenVerifier.AuthenticatedUser;
import com.pfa.interviewai.domain.model.session.Difficulty;
import com.pfa.interviewai.domain.model.session.InterviewType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Locale;

/** Parcours adaptatif (endpoints 6 à 9), utilisé par Android et par le nouveau web (ADR-12). */
@RestController
@RequestMapping("/api/sessions")
class AdaptiveSessionController {

    /** Paquetage des enums du legacy, repris dans le message de valueOf renvoyé tel quel en 400. */
    static final String LEGACY_ENUM_PACKAGE = "com.pfa.interviewai.model.enums.";
    static final int MIN_QUESTIONS = 1;
    static final int MAX_QUESTIONS = 20;

    private final StartAdaptiveSessionUseCase start;
    private final SubmitAdaptiveAnswerUseCase submit;
    private final GetSessionStateUseCase state;
    private final EndSessionUseCase end;

    AdaptiveSessionController(StartAdaptiveSessionUseCase start, SubmitAdaptiveAnswerUseCase submit,
                              GetSessionStateUseCase state, EndSessionUseCase end) {
        this.start = start;
        this.submit = submit;
        this.state = state;
        this.end = end;
    }

    @PostMapping("/start")
    @LegacyErrors(ErrorProfile.SESSION_START)
    StartSessionResponse start(@AuthenticationPrincipal AuthenticatedUser user,
                               @RequestBody(required = false) StartSessionRequest request,
                               @RequestHeader(value = AiProviderResolver.HEADER, required = false) String provider) {
        Requests.require(request);
        if (Requests.isBlank(request.type())) {
            throw ApiException.badRequest("type is required");
        }
        if (Requests.isBlank(request.position())) {
            throw ApiException.badRequest("position is required");
        }
        int count = request.questionCount() != null ? request.questionCount() : 0;
        if (count < MIN_QUESTIONS || count > MAX_QUESTIONS) {
            throw ApiException.badRequest("questionCount must be between 1 and 20");
        }
        InterviewType type = parse(InterviewType.class, request.type());
        Difficulty difficulty = request.difficulty() != null
                ? parse(Difficulty.class, request.difficulty())
                : Difficulty.MID;

        StartedSession started = start.start(new StartSessionCommand(user.userId(), type, request.position(),
                difficulty, count, AiProviderResolver.fromHeader(provider)));
        return new StartSessionResponse(started.sessionId(), JsonMapper.question(started.firstQuestion()));
    }

    @PostMapping("/{id}/answer")
    @LegacyErrors(ErrorProfile.SESSION_ANSWER)
    AnswerFeedbackResponse answer(@AuthenticationPrincipal AuthenticatedUser user,
                                  @PathVariable("id") String sessionId,
                                  @RequestBody(required = false) SubmitAnswerRequest request,
                                  @RequestHeader(value = AiProviderResolver.HEADER, required = false) String provider) {
        String questionId = request != null ? request.questionId() : null;
        String answerText = request != null ? request.answerText() : null;
        if (Requests.isBlank(questionId)) {
            throw ApiException.badRequest("questionId is required");
        }
        if (Requests.isBlank(answerText)) {
            throw ApiException.badRequest("answerText is required");
        }
        AnswerOutcome outcome = submit.submit(new SubmitAnswerCommand(user.userId(), sessionId, questionId,
                answerText, AiProviderResolver.fromHeader(provider)));
        return new AnswerFeedbackResponse(JsonMapper.feedback(outcome.feedback()),
                JsonMapper.question(outcome.nextQuestion()), JsonMapper.summary(outcome.summary()));
    }

    @GetMapping("/{id}")
    @LegacyErrors(ErrorProfile.SESSION_READ)
    SessionStateResponse get(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable("id") String sessionId) {
        return JsonMapper.state(state.getState(user.userId(), sessionId));
    }

    @PostMapping("/{id}/end")
    @LegacyErrors(ErrorProfile.SESSION_READ)
    SessionSummaryJson end(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable("id") String sessionId,
                           @RequestHeader(value = AiProviderResolver.HEADER, required = false) String provider) {
        return JsonMapper.summary(end.end(user.userId(), sessionId, AiProviderResolver.fromHeader(provider)));
    }

    /** Enum.valueOf du legacy : majuscules, et message « No enum constant … » en cas d'échec. */
    private static <E extends Enum<E>> E parse(Class<E> type, String raw) {
        String value = raw.toUpperCase(Locale.ROOT);
        try {
            return Enum.valueOf(type, value);
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest("No enum constant " + LEGACY_ENUM_PACKAGE + type.getSimpleName() + "." + value);
        }
    }
}
