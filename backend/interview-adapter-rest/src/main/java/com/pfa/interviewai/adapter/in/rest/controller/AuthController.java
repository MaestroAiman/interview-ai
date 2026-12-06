package com.pfa.interviewai.adapter.in.rest.controller;

import com.pfa.interviewai.adapter.in.rest.dto.AuthResponse;
import com.pfa.interviewai.adapter.in.rest.dto.LoginRequest;
import com.pfa.interviewai.adapter.in.rest.dto.RegisterRequest;
import com.pfa.interviewai.adapter.in.rest.error.ErrorProfile;
import com.pfa.interviewai.adapter.in.rest.error.LegacyErrors;
import com.pfa.interviewai.adapter.in.rest.security.AuthCookies;
import com.pfa.interviewai.application.port.in.AuthResult;
import com.pfa.interviewai.application.port.in.LoginUseCase;
import com.pfa.interviewai.application.port.in.LoginUseCase.LoginCommand;
import com.pfa.interviewai.application.port.in.RegisterUserUseCase;
import com.pfa.interviewai.application.port.in.RegisterUserUseCase.RegisterCommand;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Endpoints 1 à 3. Le login pose aussi le cookie du web ; l'inscription ne connecte pas (parité). */
@RestController
@RequestMapping("/api/auth")
class AuthController {

    private final RegisterUserUseCase register;
    private final LoginUseCase login;
    private final AuthCookies cookies;

    AuthController(RegisterUserUseCase register, LoginUseCase login, AuthCookies cookies) {
        this.register = register;
        this.login = login;
        this.cookies = cookies;
    }

    @PostMapping("/register")
    @LegacyErrors(ErrorProfile.AUTH_REGISTER)
    AuthResponse register(@RequestBody(required = false) RegisterRequest request) {
        Requests.require(request);
        AuthResult result = register.register(
                new RegisterCommand(request.name(), request.email(), request.password()));
        return response(result);
    }

    @PostMapping("/login")
    @LegacyErrors(ErrorProfile.AUTH_LOGIN)
    ResponseEntity<AuthResponse> login(@RequestBody(required = false) LoginRequest request) {
        Requests.require(request);
        AuthResult result = login.login(new LoginCommand(request.email(), request.password()));
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookies.issue(result.token()))
                .body(response(result));
    }

    /** Sans état côté serveur : on supprime seulement le cookie du web. */
    @PostMapping("/logout")
    ResponseEntity<Void> logout() {
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookies.clear())
                .contentLength(0)
                .build();
    }

    private static AuthResponse response(AuthResult r) {
        return new AuthResponse(r.token(), r.userId(), r.name(), r.role());
    }
}
