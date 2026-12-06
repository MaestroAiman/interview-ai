package com.pfa.interviewai.application.port.in;

import com.pfa.interviewai.domain.model.session.InterviewSession;

import java.util.List;

public interface GetAdminDashboardUseCase {

    AdminDashboardView getDashboard();

    record AdminDashboardView(long totalUsers, long completedSessions, long inProgressSessions,
                              float platformAvgScore, List<InterviewSession> sessions) {
    }
}
