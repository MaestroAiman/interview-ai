package com.pfa.interviewai.bootstrap.config;

import com.pfa.interviewai.application.port.out.AccessTokenIssuer;
import com.pfa.interviewai.application.port.out.AiProviderRegistry;
import com.pfa.interviewai.application.port.out.AnswerRepository;
import com.pfa.interviewai.application.port.out.CvTextExtractor;
import com.pfa.interviewai.application.port.out.FeedbackRepository;
import com.pfa.interviewai.application.port.out.IdGenerator;
import com.pfa.interviewai.application.port.out.PasswordHasher;
import com.pfa.interviewai.application.port.out.QuestionRepository;
import com.pfa.interviewai.application.port.out.SessionRepository;
import com.pfa.interviewai.application.port.out.UserRepository;
import com.pfa.interviewai.application.service.AdaptiveSessionService;
import com.pfa.interviewai.application.service.AdminService;
import com.pfa.interviewai.application.service.AiHealthService;
import com.pfa.interviewai.application.service.AuthService;
import com.pfa.interviewai.application.service.BenchmarkService;
import com.pfa.interviewai.application.service.ClassicSessionService;
import com.pfa.interviewai.application.service.CvAnalysisService;
import com.pfa.interviewai.application.service.HistoryService;
import com.pfa.interviewai.application.service.ProfileService;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/** Services applicatifs déclarés en @Bean : le module application reste sans annotation Spring. */
@Configuration(proxyBeanMethods = false)
public class UseCaseConfig {

    static final String AI_EXECUTOR = "aiTaskExecutor";

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    IdGenerator idGenerator() {
        return () -> UUID.randomUUID().toString();
    }

    /** Pool borné dédié aux appels d'IA parallèles (8 threads « ai-task-n », comme AiTaskExecutor du legacy). */
    @Bean(name = AI_EXECUTOR, destroyMethod = "shutdown")
    ExecutorService aiTaskExecutor(InterviewProperties props) {
        AtomicInteger counter = new AtomicInteger();
        return Executors.newFixedThreadPool(props.ai().executorPoolSize(), runnable -> {
            Thread thread = new Thread(runnable, "ai-task-" + counter.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        });
    }

    @Bean
    AuthService authService(UserRepository users, PasswordHasher hasher, AccessTokenIssuer tokens,
                            IdGenerator ids, Clock clock) {
        return new AuthService(users, hasher, tokens, ids, clock);
    }

    @Bean
    ProfileService profileService(UserRepository users) {
        return new ProfileService(users);
    }

    @Bean
    AdaptiveSessionService adaptiveSessionService(SessionRepository sessions, QuestionRepository questions,
                                                  AnswerRepository answers, FeedbackRepository feedbacks,
                                                  AiProviderRegistry ai, IdGenerator ids, Clock clock,
                                                  @Qualifier(AI_EXECUTOR) ExecutorService executor) {
        return new AdaptiveSessionService(sessions, questions, answers, feedbacks, ai, ids, clock, executor);
    }

    @Bean
    ClassicSessionService classicSessionService(SessionRepository sessions, QuestionRepository questions,
                                                FeedbackRepository feedbacks, AiProviderRegistry ai,
                                                IdGenerator ids, Clock clock) {
        return new ClassicSessionService(sessions, questions, feedbacks, ai, ids, clock);
    }

    @Bean
    HistoryService historyService(SessionRepository sessions, QuestionRepository questions,
                                  AnswerRepository answers, FeedbackRepository feedbacks, Clock clock) {
        return new HistoryService(sessions, questions, answers, feedbacks, clock);
    }

    @Bean
    CvAnalysisService cvAnalysisService(CvTextExtractor extractor, AiProviderRegistry ai) {
        return new CvAnalysisService(extractor, ai);
    }

    @Bean
    AiHealthService aiHealthService(AiProviderRegistry ai) {
        return new AiHealthService(ai);
    }

    @Bean
    AdminService adminService(UserRepository users, SessionRepository sessions, AnswerRepository answers,
                              FeedbackRepository feedbacks, PasswordHasher hasher, IdGenerator ids, Clock clock) {
        return new AdminService(users, sessions, answers, feedbacks, hasher, ids, clock);
    }

    @Bean
    BenchmarkService benchmarkService(AiProviderRegistry ai, @Qualifier(AI_EXECUTOR) ExecutorService executor) {
        return new BenchmarkService(ai, executor);
    }
}
