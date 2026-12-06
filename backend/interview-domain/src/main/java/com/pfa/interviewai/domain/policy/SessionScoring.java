package com.pfa.interviewai.domain.policy;

import com.pfa.interviewai.domain.model.feedback.Feedback;

import java.util.List;
import java.util.Optional;

/** Moyennes de fin de session ; vide si aucun feedback (le legacy laisse alors les scores intacts). */
public final class SessionScoring {

    private SessionScoring() {
    }

    public static Optional<ScoreAverages> averages(List<Feedback> feedbacks) {
        if (feedbacks == null || feedbacks.isEmpty()) {
            return Optional.empty();
        }
        double overall = 0, relevance = 0, clarity = 0, sentiment = 0;
        for (Feedback f : feedbacks) {
            overall += f.overallScore();
            relevance += f.relevanceScore();
            clarity += f.clarityScore();
            sentiment += f.sentimentScore();
        }
        int n = feedbacks.size();
        return Optional.of(new ScoreAverages((float) (overall / n), (float) (relevance / n),
                (float) (clarity / n), (float) (sentiment / n)));
    }
}
