package com.pfa.interviewai.domain.policy;

import org.junit.jupiter.api.Test;

import java.util.List;

import static com.pfa.interviewai.domain.Fixtures.feedback;
import static org.assertj.core.api.Assertions.assertThat;

class SessionScoringTest {

    @Test
    void emptyWhenNoFeedback() {
        assertThat(SessionScoring.averages(List.of())).isEmpty();
    }

    @Test
    void averagesTheFourScores() {
        var avg = SessionScoring.averages(List.of(feedback(8, 6, 4, 2, 0), feedback(6, 8, 6, 4, 0))).orElseThrow();
        assertThat(avg).isEqualTo(new ScoreAverages(7f, 7f, 5f, 3f));
    }
}
