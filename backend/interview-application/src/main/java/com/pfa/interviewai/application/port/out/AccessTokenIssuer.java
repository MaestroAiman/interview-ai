package com.pfa.interviewai.application.port.out;

public interface AccessTokenIssuer {

    String issue(String email, String userId, String role);
}
