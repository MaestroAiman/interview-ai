package com.pfa.interviewai.domain.policy;

import java.util.List;

/** Série du graphique « Progress » : libellés « Session n » et scores sur 10. */
public record ProgressSeries(List<String> labels, List<Float> scores) {

    public ProgressSeries {
        labels = List.copyOf(labels);
        scores = List.copyOf(scores);
    }
}
