package com.pfa.interviewai.domain.model.question;

import com.pfa.interviewai.domain.support.Lists;

import java.util.List;

/** Question produite par l'IA en mode adaptatif, avant d'être rattachée à une session. */
public record GeneratedQuestion(
        String content,
        String category,
        String aiDifficulty,
        int estimatedDurationSeconds,
        List<String> expectedKeywords) {

    public GeneratedQuestion {
        expectedKeywords = Lists.immutable(expectedKeywords);
    }

    public static GeneratedQuestion plain(String content) {
        return new GeneratedQuestion(content, null, null, 0, List.of());
    }
}
