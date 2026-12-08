package com.pfa.interviewai.adapter.in.rest.dto;

import java.util.List;

/** platformAvgScore = moyenne des overallScore strictement positifs des sessions COMPLETED. */
public record AdminDashboardResponse(
        int totalUsers,
        long completedCount,
        long inProgressCount,
        float platformAvgScore,
        List<SessionRow> sessions) {

    public record SessionRow(String id, String userId, String position, String type, String difficulty,
                             float overallScore, String status, String startedAt) {
    }
}
