package com.pfa.interviewai.domain.policy;

import com.pfa.interviewai.domain.model.ai.AdaptiveLevel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static com.pfa.interviewai.domain.Fixtures.feedback;
import static org.assertj.core.api.Assertions.assertThat;

class AdaptiveDifficultyPolicyTest {

    @Test
    void defaultsToIntermediateWithoutHistory() {
        assertThat(AdaptiveDifficultyPolicy.nextLevel(List.of())).isEqualTo(AdaptiveLevel.INTERMEDIATE);
        assertThat(AdaptiveDifficultyPolicy.nextLevel(null)).isEqualTo(AdaptiveLevel.INTERMEDIATE);
    }

    @ParameterizedTest
    @CsvSource({"75,ADVANCED", "74.9,INTERMEDIATE", "45,INTERMEDIATE", "44.9,BEGINNER", "0,BEGINNER", "100,ADVANCED"})
    void appliesThresholdsOnAverageGlobalScore(float score, AdaptiveLevel expected) {
        assertThat(AdaptiveDifficultyPolicy.nextLevel(List.of(feedback(0, 0, 0, 0, score)))).isEqualTo(expected);
    }

    @Test
    void averagesAllPreviousFeedbacks() {
        var history = List.of(feedback(0, 0, 0, 0, 100), feedback(0, 0, 0, 0, 50));
        assertThat(AdaptiveDifficultyPolicy.nextLevel(history)).isEqualTo(AdaptiveLevel.ADVANCED);
    }
}
