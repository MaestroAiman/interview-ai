package com.pfa.interviewai.domain.model.question;

import com.pfa.interviewai.domain.support.Lists;

import java.util.List;

public record Question(
        String id,
        String sessionId,
        String content,
        int order,
        String category,
        String aiDifficulty,
        int estimatedDurationSeconds,
        List<String> expectedKeywords) {

    public Question {
        expectedKeywords = Lists.immutable(expectedKeywords);
    }

    public static Question from(String id, String sessionId, int order, GeneratedQuestion generated) {
        return new Question(id, sessionId, generated.content(), order, generated.category(),
                generated.aiDifficulty(), generated.estimatedDurationSeconds(), generated.expectedKeywords());
    }

    /** Forme utilisée dans le prompt « questions déjà posées » du mode adaptatif. */
    public String describeForPrompt() {
        return content + " [category: " + (category != null ? category : "General") + "]";
    }
}
