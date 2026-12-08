package com.pfa.interviewai.domain.policy;

import com.pfa.interviewai.domain.model.session.InterviewSession;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;

import static com.pfa.interviewai.domain.Fixtures.session;
import static com.pfa.interviewai.domain.model.session.InterviewType.DOMAIN;
import static com.pfa.interviewai.domain.model.session.InterviewType.HR;
import static com.pfa.interviewai.domain.model.session.InterviewType.TECHNICAL;
import static com.pfa.interviewai.domain.model.session.SessionStatus.COMPLETED;
import static com.pfa.interviewai.domain.model.session.SessionStatus.IN_PROGRESS;
import static org.assertj.core.api.Assertions.assertThat;

class UserDashboardCalculatorTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 3, 10);

    @Test
    void emptyDashboard() {
        UserDashboard d = UserDashboardCalculator.compute(List.of(), TODAY, ZoneOffset.UTC);
        assertThat(d.totalSessions()).isZero();
        assertThat(d.averageScoreFormatted()).isEqualTo("0.0");
        assertThat(d.bestType()).isEqualTo("—");
        assertThat(d.streakDays()).isZero();
        assertThat(d.progress().labels()).isEmpty();
    }

    @Test
    void averageIncludesInProgressSessionsAndBestTypeIsMostFrequent() {
        List<InterviewSession> sessions = List.of(
                session("1", HR, COMPLETED, 9, "2026-03-01T10:00:00Z"),
                session("2", TECHNICAL, COMPLETED, 6, "2026-03-02T10:00:00Z"),
                session("3", TECHNICAL, IN_PROGRESS, 0, "2026-03-03T10:00:00Z"));
        UserDashboard d = UserDashboardCalculator.compute(sessions, TODAY, ZoneOffset.UTC);
        assertThat(d.totalSessions()).isEqualTo(3);
        assertThat(d.averageScore()).isEqualTo(5f);
        assertThat(d.averageScoreFormatted()).isEqualTo("5.0");
        assertThat(d.bestType()).isEqualTo("Technical");
    }

    @Test
    void streakCountsConsecutiveDaysEndingToday() {
        List<InterviewSession> sessions = List.of(
                session("1", HR, COMPLETED, 5, "2026-03-10T08:00:00Z"),
                session("2", HR, COMPLETED, 5, "2026-03-09T08:00:00Z"),
                session("3", HR, COMPLETED, 5, "2026-03-09T20:00:00Z"),
                session("4", HR, COMPLETED, 5, "2026-03-07T08:00:00Z"));
        assertThat(UserDashboardCalculator.compute(sessions, TODAY, ZoneOffset.UTC).streakDays()).isEqualTo(2);
    }

    @Test
    void streakIsZeroWithoutSessionToday() {
        var sessions = List.of(session("1", HR, COMPLETED, 5, "2026-03-09T08:00:00Z"));
        assertThat(UserDashboardCalculator.compute(sessions, TODAY, ZoneOffset.UTC).streakDays()).isZero();
    }

    @Test
    void streakUsesTheCallerTimeZone() {
        // 23:30 UTC le 9 mars = 00:30 le 10 mars à Paris.
        var sessions = List.of(session("1", DOMAIN, COMPLETED, 5, "2026-03-09T23:30:00Z"));
        assertThat(UserDashboardCalculator.compute(sessions, TODAY, ZoneOffset.UTC).streakDays()).isZero();
        assertThat(UserDashboardCalculator.compute(sessions, TODAY, ZoneId.of("Europe/Paris")).streakDays())
                .isEqualTo(1);
    }

    @Test
    void ignoresUnparsableDates() {
        var sessions = List.of(session("1", DOMAIN, COMPLETED, 5, "not-a-date"), session("2", DOMAIN, COMPLETED, 5, null));
        assertThat(UserDashboardCalculator.compute(sessions, TODAY, ZoneOffset.UTC).streakDays()).isZero();
    }

    @Test
    void recentSessionsAreTheFiveNewest() {
        List<InterviewSession> sessions = List.of(
                session("a", HR, COMPLETED, 1, "2026-03-01T00:00:00Z"),
                session("b", HR, COMPLETED, 1, "2026-03-02T00:00:00Z"),
                session("c", HR, COMPLETED, 1, "2026-03-03T00:00:00Z"),
                session("d", HR, COMPLETED, 1, "2026-03-04T00:00:00Z"),
                session("e", HR, COMPLETED, 1, "2026-03-05T00:00:00Z"),
                session("f", HR, COMPLETED, 1, "2026-03-06T00:00:00Z"));
        var recent = UserDashboardCalculator.compute(sessions, TODAY, ZoneOffset.UTC).recentSessions();
        assertThat(recent).extracting(InterviewSession::id).containsExactly("f", "e", "d", "c", "b");
    }

    @Test
    void progressListsCompletedSessionsChronologically() {
        List<InterviewSession> sessions = List.of(
                session("old", HR, COMPLETED, 4, "2026-03-01T00:00:00Z"),
                session("running", HR, IN_PROGRESS, 0, "2026-03-02T00:00:00Z"),
                session("new", HR, COMPLETED, 8, "2026-03-03T00:00:00Z"));
        ProgressSeries p = UserDashboardCalculator.progress(sessions);
        assertThat(p.labels()).containsExactly("Session 1", "Session 2");
        assertThat(p.scores()).containsExactly(4f, 8f);
    }
}
