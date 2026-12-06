package com.pfa.interviewai.application.port.in;

public interface LoginUseCase {

    AuthResult login(LoginCommand command);

    record LoginCommand(String email, String password) {
    }
}
