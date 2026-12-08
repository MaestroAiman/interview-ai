package com.pfa.interviewai.application.port.in;

public record AuthResult(String token, String userId, String name, String role) {
}
