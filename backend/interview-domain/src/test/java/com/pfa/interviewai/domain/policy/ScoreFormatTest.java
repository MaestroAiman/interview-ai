package com.pfa.interviewai.domain.policy;

import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

class ScoreFormatTest {

    @Test
    void usesDotWhateverTheDefaultLocale() {
        Locale previous = Locale.getDefault();
        try {
            Locale.setDefault(Locale.FRANCE);
            assertThat(ScoreFormat.oneDecimal(7.25)).isEqualTo("7.3");
            assertThat(ScoreFormat.oneDecimal(0)).isEqualTo("0.0");
        } finally {
            Locale.setDefault(previous);
        }
    }
}
