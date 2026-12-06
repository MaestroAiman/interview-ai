package com.pfa.interviewai.adapter.in.rest.mapper;

import com.pfa.interviewai.adapter.in.rest.dto.AdminDashboardResponse;
import com.pfa.interviewai.adapter.in.rest.dto.AnswerJson;
import com.pfa.interviewai.adapter.in.rest.dto.BenchmarkResultResponse;
import com.pfa.interviewai.adapter.in.rest.dto.CvAnalysisResponse;
import com.pfa.interviewai.adapter.in.rest.dto.FeedbackJson;
import com.pfa.interviewai.adapter.in.rest.dto.HealthStatusResponse;
import com.pfa.interviewai.adapter.in.rest.dto.HistoryDetailsResponse;
import com.pfa.interviewai.adapter.in.rest.dto.HistoryPageResponse;
import com.pfa.interviewai.adapter.in.rest.dto.InterviewSessionJson;
import com.pfa.interviewai.adapter.in.rest.dto.ProgressResponse;
import com.pfa.interviewai.adapter.in.rest.dto.QuestionJson;
import com.pfa.interviewai.adapter.in.rest.dto.SessionStateResponse;
import com.pfa.interviewai.adapter.in.rest.dto.SessionSummaryJson;
import com.pfa.interviewai.adapter.in.rest.dto.UserAdminResponse;
import com.pfa.interviewai.adapter.in.rest.dto.UserDashboardResponse;
import com.pfa.interviewai.application.port.in.BenchmarkAiProvidersUseCase.BenchmarkResult;
import com.pfa.interviewai.application.port.in.BenchmarkAiProvidersUseCase.ProviderResult;
import com.pfa.interviewai.application.port.in.CheckAiHealthUseCase.AiHealth;
import com.pfa.interviewai.application.port.in.GetAdminDashboardUseCase.AdminDashboardView;
import com.pfa.interviewai.application.port.in.GetHistoryPageUseCase.HistoryPage;
import com.pfa.interviewai.application.port.in.SessionDetailsView;
import com.pfa.interviewai.domain.model.answer.Answer;
import com.pfa.interviewai.domain.model.cv.CvRecommendation;
import com.pfa.interviewai.domain.model.feedback.Feedback;
import com.pfa.interviewai.domain.model.question.Question;
import com.pfa.interviewai.domain.model.session.InterviewSession;
import com.pfa.interviewai.domain.model.session.SessionSummary;
import com.pfa.interviewai.domain.model.user.User;
import com.pfa.interviewai.domain.policy.ProgressSeries;
import com.pfa.interviewai.domain.policy.ScoreFormat;
import com.pfa.interviewai.domain.policy.UserDashboard;

import java.util.List;
import java.util.function.Function;

/** Domaine → JSON du contrat Android (couche anticorruption, ADR-13). Méthodes tolérantes au null. */
public final class JsonMapper {

    private JsonMapper() {
    }

    public static QuestionJson question(Question q) {
        if (q == null) {
            return null;
        }
        return new QuestionJson(q.id(), q.sessionId(), q.content(), q.order(), q.category(), q.aiDifficulty(),
                q.estimatedDurationSeconds(), q.expectedKeywords());
    }

    public static AnswerJson answer(Answer a) {
        if (a == null) {
            return null;
        }
        return new AnswerJson(a.id(), a.sessionId(), a.questionId(), a.text(), a.submittedAt());
    }

    public static FeedbackJson feedback(Feedback f) {
        if (f == null) {
            return null;
        }
        return new FeedbackJson(f.id(), f.sessionId(), f.questionId(), f.answerText(),
                f.relevanceScore(), f.clarityScore(), f.sentimentScore(), f.overallScore(),
                f.strengths(), f.improvements(), f.suggestedAnswer(), f.shortComment(),
                f.depthScore(), f.vocabularyScore(), f.examplesScore(), f.globalScore(),
                f.levelAssessment(), f.keyStrengths(), f.criticalGaps(),
                f.positivePoints(), f.improvementPoints(), f.concreteAdvice(), f.exampleAnswer(), f.nextDifficulty(),
                ScoreFormat.oneDecimal(f.overallScore()), ScoreFormat.oneDecimal(f.relevanceScore()),
                ScoreFormat.oneDecimal(f.clarityScore()), ScoreFormat.oneDecimal(f.sentimentScore()));
    }

    public static InterviewSessionJson session(InterviewSession s) {
        if (s == null) {
            return null;
        }
        return new InterviewSessionJson(s.id(), s.userId(), name(s.type()), s.position(), name(s.difficulty()),
                name(s.status()), s.questionCount(), s.overallScore(), s.relevanceAvg(), s.clarityAvg(),
                s.sentimentAvg(), s.startedAt(), s.endedAt(), s.globalAssessment(), s.topStrengths(),
                s.priorityImprovements(), s.recommendedResources(), s.readinessLevel(),
                ScoreFormat.oneDecimal(s.overallScore()), ScoreFormat.oneDecimal(s.relevanceAvg()),
                ScoreFormat.oneDecimal(s.clarityAvg()), ScoreFormat.oneDecimal(s.sentimentAvg()));
    }

    public static SessionSummaryJson summary(SessionSummary s) {
        if (s == null) {
            return null;
        }
        return new SessionSummaryJson(s.overallScore(), s.globalAssessment(), s.topStrengths(),
                s.priorityImprovements(), s.recommendedResources(), s.readinessLevel());
    }

    public static SessionStateResponse state(SessionDetailsView v) {
        int total = v.session() != null ? v.session().questionCount() : 0;
        return new SessionStateResponse(session(v.session()), map(v.questions(), JsonMapper::question),
                map(v.answers(), JsonMapper::answer), map(v.feedbacks(), JsonMapper::feedback),
                total, v.feedbacks() != null ? v.feedbacks().size() : 0);
    }

    public static HistoryDetailsResponse details(SessionDetailsView v) {
        return new HistoryDetailsResponse(session(v.session()), map(v.questions(), JsonMapper::question),
                map(v.answers(), JsonMapper::answer), map(v.feedbacks(), JsonMapper::feedback));
    }

    /** totalPages = ceil(total / size), 0 si size vaut 0 (comme HistoryPageDto). */
    public static HistoryPageResponse historyPage(HistoryPage p) {
        int totalPages = p.size() > 0 ? (int) Math.ceil((double) p.total() / p.size()) : 0;
        return new HistoryPageResponse(p.page(), p.size(), p.total(), totalPages,
                map(p.content(), JsonMapper::session));
    }

    public static CvAnalysisResponse cv(CvRecommendation r) {
        return new CvAnalysisResponse(r.type(), r.position(), r.difficulty(), r.reasoning());
    }

    public static HealthStatusResponse health(AiHealth h) {
        return new HealthStatusResponse(h.provider(), h.status(), h.message(), h.latencyMs(), h.model(), h.url());
    }

    public static AdminDashboardResponse adminDashboard(AdminDashboardView v) {
        List<AdminDashboardResponse.SessionRow> rows = map(v.sessions(), s -> new AdminDashboardResponse.SessionRow(
                s.id(), s.userId(), s.position(), name(s.type()), name(s.difficulty()), s.overallScore(),
                name(s.status()), s.startedAt()));
        return new AdminDashboardResponse((int) v.totalUsers(), v.completedSessions(), v.inProgressSessions(),
                v.platformAvgScore(), rows);
    }

    public static UserAdminResponse user(User u) {
        return new UserAdminResponse(u.id(), u.name(), u.email(), u.role().name(), u.targetPosition(),
                u.createdAt());
    }

    public static BenchmarkResultResponse benchmark(BenchmarkResult r) {
        return new BenchmarkResultResponse(r.operation(), r.prompt(), provider(r.claude()), provider(r.ollama()));
    }

    public static ProgressResponse progress(ProgressSeries p) {
        return new ProgressResponse(p.labels(), p.scores());
    }

    public static UserDashboardResponse dashboard(UserDashboard d) {
        return new UserDashboardResponse(d.totalSessions(), d.averageScore(), d.averageScoreFormatted(), d.bestType(),
                d.streakDays(), map(d.recentSessions(), JsonMapper::session), progress(d.progress()));
    }

    private static BenchmarkResultResponse.ProviderResult provider(ProviderResult p) {
        return new BenchmarkResultResponse.ProviderResult(p.provider(), p.latencyMs(), p.response(), p.status(),
                p.error());
    }

    private static String name(Enum<?> value) {
        return value != null ? value.name() : null;
    }

    private static <T, R> List<R> map(List<T> source, Function<T, R> mapper) {
        return source == null ? List.of() : source.stream().map(mapper).toList();
    }
}
