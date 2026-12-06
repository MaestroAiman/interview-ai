package com.pfa.interviewai.domain.policy;

import com.pfa.interviewai.domain.model.ai.AdaptiveLevel;
import com.pfa.interviewai.domain.model.feedback.Feedback;

import java.util.List;

/** Niveau de la prochaine question : moyenne des globalScore (50 sans historique), seuils 75 et 45. */
public final class AdaptiveDifficultyPolicy {

    public static final double DEFAULT_SCORE = 50.0;
    public static final double ADVANCED_THRESHOLD = 75.0;
    public static final double INTERMEDIATE_THRESHOLD = 45.0;

    private AdaptiveDifficultyPolicy() {
    }

    public static AdaptiveLevel nextLevel(List<Feedback> previousFeedbacks) {
        double avg = previousFeedbacks == null ? DEFAULT_SCORE : previousFeedbacks.stream()
                .mapToDouble(Feedback::globalScore)
                .average()
                .orElse(DEFAULT_SCORE);
        if (avg >= ADVANCED_THRESHOLD) {
            return AdaptiveLevel.ADVANCED;
        }
        return avg >= INTERMEDIATE_THRESHOLD ? AdaptiveLevel.INTERMEDIATE : AdaptiveLevel.BEGINNER;
    }
}
