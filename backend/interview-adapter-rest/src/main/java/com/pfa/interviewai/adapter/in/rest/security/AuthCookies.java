package com.pfa.interviewai.adapter.in.rest.security;

import com.pfa.interviewai.adapter.in.rest.RestSettings;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/** Cookie {@code interview_jwt} du web (ADR-07) : HttpOnly, SameSite, Secure configurable. */
@Component
public class AuthCookies {

    private final RestSettings.Cookie settings;

    public AuthCookies(RestSettings settings) {
        this.settings = settings.cookie();
    }

    public String issue(String token) {
        return base(token).maxAge(settings.maxAgeSeconds()).build().toString();
    }

    public String clear() {
        return base("").maxAge(0).build().toString();
    }

    private ResponseCookie.ResponseCookieBuilder base(String value) {
        return ResponseCookie.from(settings.name(), value)
                .httpOnly(true)
                .secure(settings.secure())
                .path(settings.path())
                .sameSite(settings.sameSite());
    }
}
