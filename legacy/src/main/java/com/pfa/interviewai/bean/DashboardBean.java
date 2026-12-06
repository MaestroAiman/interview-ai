package com.pfa.interviewai.bean;

import com.pfa.interviewai.model.InterviewSession;
import com.pfa.interviewai.model.enums.InterviewType;
import com.pfa.interviewai.model.enums.SessionStatus;
import com.pfa.interviewai.service.SessionService;
import jakarta.faces.view.ViewScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;

import java.io.Serializable;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;

@Named
@ViewScoped
public class DashboardBean implements Serializable {

    private static final Logger log = Logger.getLogger(DashboardBean.class.getName());

    @Inject private SessionService sessionService;
    @Inject private AuthBean authBean;

    private List<InterviewSession> recentSessions = Collections.emptyList();
    private List<InterviewSession> completedSessions = Collections.emptyList();
    private DashboardStats stats = new DashboardStats();

    public void init() {
        try {
            if (authBean.getCurrentUser() == null) return;
            List<InterviewSession> all = sessionService.findByUserId(
                authBean.getCurrentUser().getId());

            recentSessions = all.stream().limit(5).toList();
            completedSessions = all.stream()
                .filter(s -> s.getStatus() == SessionStatus.COMPLETED)
                .toList();

            stats.totalSessions = all.size();
            stats.streakDays = computeStreakDays(all);
            if (!all.isEmpty()) {
                double avg = all.stream()
                    .mapToDouble(InterviewSession::getOverallScore).average().orElse(0);
                stats.averageScore = (float) avg;
                stats.averageScoreFormatted = String.format("%.1f", avg);

                Map<InterviewType, Long> typeCounts = all.stream()
                    .filter(s -> s.getType() != null)
                    .collect(Collectors.groupingBy(InterviewSession::getType, Collectors.counting()));
                typeCounts.entrySet().stream()
                    .max(Map.Entry.comparingByValue())
                    .ifPresent(e -> stats.bestType = e.getKey().getLabel());
            }
        } catch (Exception e) {
            log.log(Level.WARNING, "Failed to load dashboard data", e);
        }
    }

    // Consecutive calendar days, ending today, with at least one session started.
    private int computeStreakDays(List<InterviewSession> sessions) {
        Set<LocalDate> practiceDays = sessions.stream()
            .map(InterviewSession::getStartedAt)
            .filter(Objects::nonNull)
            .map(this::toLocalDate)
            .filter(Objects::nonNull)
            .collect(Collectors.toSet());

        int streak = 0;
        LocalDate day = LocalDate.now();
        while (practiceDays.contains(day)) {
            streak++;
            day = day.minusDays(1);
        }
        return streak;
    }

    private LocalDate toLocalDate(String isoInstant) {
        try {
            return Instant.parse(isoInstant).atZone(ZoneId.systemDefault()).toLocalDate();
        } catch (Exception e) {
            return null;
        }
    }

    public List<InterviewSession> getRecentSessions() { return recentSessions; }
    public DashboardStats getStats()                   { return stats; }

    public String getScoresJson() {
        String values = completedSessions.stream()
            .map(s -> String.valueOf(s.getOverallScore()))
            .collect(Collectors.joining(","));
        return "[" + values + "]";
    }

    public String getLabelsJson() {
        int[] i = {1};
        String labels = completedSessions.stream()
            .map(s -> "\"Session " + i[0]++ + "\"")
            .collect(Collectors.joining(","));
        return "[" + labels + "]";
    }

    public static class DashboardStats implements Serializable {
        int totalSessions;
        float averageScore;
        String averageScoreFormatted = "0.0";
        String bestType = "—";
        int streakDays;

        public int getTotalSessions()           { return totalSessions; }
        public float getAverageScore()          { return averageScore; }
        public String getAverageScoreFormatted(){ return averageScoreFormatted; }
        public String getBestType()             { return bestType; }
        public int getStreakDays()              { return streakDays; }
    }
}
