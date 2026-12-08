package com.pfa.interviewai.application.service;

import com.pfa.interviewai.application.port.in.GetHistoryPageUseCase;
import com.pfa.interviewai.application.port.in.GetProgressUseCase;
import com.pfa.interviewai.application.port.in.GetSessionDetailsUseCase;
import com.pfa.interviewai.application.port.in.GetUserDashboardUseCase;
import com.pfa.interviewai.application.port.in.SessionDetailsView;
import com.pfa.interviewai.application.port.out.AnswerRepository;
import com.pfa.interviewai.application.port.out.FeedbackRepository;
import com.pfa.interviewai.application.port.out.QuestionRepository;
import com.pfa.interviewai.application.port.out.SessionRepository;
import com.pfa.interviewai.domain.model.session.InterviewSession;
import com.pfa.interviewai.domain.policy.ProgressSeries;
import com.pfa.interviewai.domain.policy.UserDashboard;
import com.pfa.interviewai.domain.policy.UserDashboardCalculator;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

/** Historique paginé, détail d'une session, tableau de bord et progression (11, 12, W1, W2). */
public class HistoryService implements GetHistoryPageUseCase, GetSessionDetailsUseCase,
        GetUserDashboardUseCase, GetProgressUseCase {

    private final SessionRepository sessions;
    private final QuestionRepository questions;
    private final AnswerRepository answers;
    private final FeedbackRepository feedbacks;
    private final Clock clock;
    private final SessionLoader loader;

    public HistoryService(SessionRepository sessions, QuestionRepository questions, AnswerRepository answers,
                          FeedbackRepository feedbacks, Clock clock) {
        this.sessions = sessions;
        this.questions = questions;
        this.answers = answers;
        this.feedbacks = feedbacks;
        this.clock = clock;
        this.loader = new SessionLoader(sessions);
    }

    @Override
    public HistoryPage getPage(String userId, int page, int size) {
        List<InterviewSession> all = sessions.findByUserId(userId);
        int from = (int) Math.min((long) page * size, all.size());
        int to = Math.min(from + size, all.size());
        return new HistoryPage(page, size, all.size(), List.copyOf(all.subList(from, to)));
    }

    @Override
    public SessionDetailsView getDetails(Requester requester, String sessionId) {
        InterviewSession session = requester.admin()
                ? loader.load(sessionId)
                : loader.loadOwned(sessionId, requester.userId());
        return new SessionDetailsView(session, questions.findAllBySession(sessionId),
                answers.findBySession(sessionId), feedbacks.findBySession(sessionId));
    }

    @Override
    public UserDashboard getDashboard(String userId, ZoneId zone) {
        LocalDate today = LocalDate.now(clock.withZone(zone));
        return UserDashboardCalculator.compute(sessions.findByUserId(userId), today, zone);
    }

    @Override
    public ProgressSeries getProgress(String userId) {
        return UserDashboardCalculator.progress(sessions.findByUserId(userId));
    }
}
