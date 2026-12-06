package com.pfa.interviewai.bootstrap;

import com.pfa.interviewai.bootstrap.config.InterviewProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

// Pas d'utilisateur en mémoire : l'authentification passe uniquement par le JWT (SecurityConfig).
@SpringBootApplication(scanBasePackages = "com.pfa.interviewai",
        excludeName = "org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration")
@EnableConfigurationProperties(InterviewProperties.class)
public class InterviewAiApplication {

    public static void main(String[] args) {
        SpringApplication.run(InterviewAiApplication.class, args);
    }
}
