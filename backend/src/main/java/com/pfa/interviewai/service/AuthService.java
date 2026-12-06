package com.pfa.interviewai.service;

import com.pfa.interviewai.model.User;
import com.pfa.interviewai.repository.UserRepository;
import com.pfa.interviewai.security.JwtUtil;
import com.pfa.interviewai.security.PasswordHasher;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.concurrent.ExecutionException;

@ApplicationScoped
public class AuthService {

    @Inject private UserRepository userRepository;
    @Inject private JwtUtil jwtUtil;

    public String register(String name, String email,
                            String password, String confirmPassword)
            throws ExecutionException, InterruptedException {

        if (!password.equals(confirmPassword))
            throw new IllegalArgumentException("Passwords do not match");

        if (userRepository.existsByEmail(email))
            throw new IllegalArgumentException("Email already registered");

        User user = User.builder()
                .name(name)
                .email(email)
                .passwordHash(PasswordHasher.hash(password))
                .role("USER")
                .createdAt(java.time.Instant.now().toString())
                .build();

        userRepository.save(user);
        return jwtUtil.generateToken(user.getEmail(), user.getId(), user.getRole());
    }

    public String login(String email, String password)
            throws ExecutionException, InterruptedException {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("Invalid credentials"));

        if (!PasswordHasher.matches(password, user.getPasswordHash()))
            throw new IllegalArgumentException("Invalid credentials");

        if (PasswordHasher.isLegacySha256(user.getPasswordHash())) {
            user.setPasswordHash(PasswordHasher.hash(password));
            userRepository.update(user);
        }

        return jwtUtil.generateToken(user.getEmail(), user.getId(), user.getRole());
    }
}
