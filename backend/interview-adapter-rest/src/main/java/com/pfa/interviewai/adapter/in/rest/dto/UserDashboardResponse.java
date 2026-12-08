package com.pfa.interviewai.adapter.in.rest.dto;

import java.util.List;

/** Tableau de bord du web (W1). */
public record UserDashboardResponse(
        int totalSessions,
        float averageScore,
        String averageScoreFormatted,
        String bestType,
        int streakDays,
        List<InterviewSessionJson> recentSessions,
        ProgressResponse chart) {
}
