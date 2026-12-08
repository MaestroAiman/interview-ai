package com.pfa.interviewai.application.port.in;

import com.pfa.interviewai.domain.model.session.InterviewSession;

import java.util.List;

public interface GetHistoryPageUseCase {

    HistoryPage getPage(String userId, int page, int size);

    record HistoryPage(int page, int size, long total, List<InterviewSession> content) {
    }
}
