package com.pfa.interviewai.application.port.in;

public interface RegisterUserUseCase {

    AuthResult register(RegisterCommand command);

    record RegisterCommand(String name, String email, String password) {
    }
}
