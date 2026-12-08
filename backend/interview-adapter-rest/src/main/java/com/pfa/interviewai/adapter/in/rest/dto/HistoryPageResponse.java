package com.pfa.interviewai.adapter.in.rest.dto;

import java.util.List;

public record HistoryPageResponse(int page, int size, long totalElements, int totalPages,
                                  List<InterviewSessionJson> sessions) {
}
