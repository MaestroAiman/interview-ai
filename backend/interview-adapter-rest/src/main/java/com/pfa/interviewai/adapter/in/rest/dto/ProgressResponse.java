package com.pfa.interviewai.adapter.in.rest.dto;

import java.util.List;

/** Série « Progress » (W2) : sessions COMPLETED dans l'ordre chronologique, scores sur 10. */
public record ProgressResponse(List<String> labels, List<Float> scores) {
}
