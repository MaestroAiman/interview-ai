package com.pfa.interviewai.bootstrap;

import com.pfa.interviewai.bootstrap.config.InterviewProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication(scanBasePackages = "com.pfa.interviewai")
@EnableConfigurationProperties(InterviewProperties.class)
public class InterviewAiApplication {

    public static void main(String[] args) {
        SpringApplication.run(InterviewAiApplication.class, args);
    }
}
