package com.pfa.interviewai.service;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Dedicated, bounded thread pool for parallel AI-provider calls (adaptive
 * feedback/next-question generation, provider benchmarking), kept separate
 * from the JVM-wide ForkJoinPool.commonPool() so a slow or hung AI call
 * cannot starve unrelated async work elsewhere in the app.
 */
@ApplicationScoped
public class AiTaskExecutor {

    private static final int POOL_SIZE = 8;

    private ExecutorService executor;

    @PostConstruct
    void init() {
        executor = Executors.newFixedThreadPool(POOL_SIZE);
    }

    public ExecutorService get() {
        return executor;
    }

    @PreDestroy
    void shutdown() {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(10, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
