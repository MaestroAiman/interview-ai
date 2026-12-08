package com.pfa.interviewai.adapter.in.rest.dto;

import java.util.List;

/** Question (§4.2). category et aiDifficulty peuvent être null (parcours classique). */
public record QuestionJson(
        String id,
        String sessionId,
        String content,
        int order,
        String category,
        String aiDifficulty,
        int estimatedDurationSeconds,
        List<String> expectedKeywords) {
}
