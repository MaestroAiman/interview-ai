package com.pfa.interviewai.domain.policy;

import com.pfa.interviewai.domain.model.session.InterviewSession;

import java.util.List;

public record UserDashboard(
        int totalSessions,
        float averageScore,
        String averageScoreFormatted,
        String bestType,
        int streakDays,
        List<InterviewSession> recentSessions,
        ProgressSeries progress) {
}
