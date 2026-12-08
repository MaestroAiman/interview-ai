package com.pfa.interviewai.adapter.in.rest.controller;

import com.pfa.interviewai.adapter.in.rest.ai.AiProviderResolver;
import com.pfa.interviewai.adapter.in.rest.dto.ClassicAnswerRequest;
import com.pfa.interviewai.adapter.in.rest.dto.ClassicAnswerResponse;
import com.pfa.interviewai.adapter.in.rest.error.ErrorProfile;
import com.pfa.interviewai.adapter.in.rest.error.LegacyErrors;
import com.pfa.interviewai.adapter.in.rest.mapper.JsonMapper;
import com.pfa.interviewai.application.port.in.SubmitClassicAnswerUseCase;
import com.pfa.interviewai.application.port.in.SubmitClassicAnswerUseCase.ClassicAnswerCommand;
import com.pfa.interviewai.application.port.in.SubmitClassicAnswerUseCase.ClassicAnswerOutcome;
import com.pfa.interviewai.application.port.out.AccessTokenVerifier.AuthenticatedUser;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Parcours classique (endpoint 10), conservé par parité mais plus utilisé par le web (ADR-12).
 * Toute erreur donne 500 ; la propriété de la session est désormais vérifiée (A1).
 */
@RestController
@RequestMapping("/api/session")
class ClassicSessionController {

    private final SubmitClassicAnswerUseCase submit;

    ClassicSessionController(SubmitClassicAnswerUseCase submit) {
        this.submit = submit;
    }

    @PostMapping("/answer")
    @LegacyErrors(ErrorProfile.CLASSIC_ANSWER)
    ClassicAnswerResponse answer(@AuthenticationPrincipal AuthenticatedUser user,
                                 @RequestBody(required = false) ClassicAnswerRequest request,
                                 @RequestHeader(value = AiProviderResolver.HEADER, required = false) String provider) {
        Requests.require(request);
        ClassicAnswerOutcome outcome = submit.submit(new ClassicAnswerCommand(user.userId(), request.sessionId(),
                request.questionId(), request.answerText(), AiProviderResolver.fromHeader(provider)));
        return new ClassicAnswerResponse(JsonMapper.feedback(outcome.feedback()),
                JsonMapper.question(outcome.nextQuestion()));
    }
}
