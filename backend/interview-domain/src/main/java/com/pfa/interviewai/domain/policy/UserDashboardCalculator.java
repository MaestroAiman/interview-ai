package com.pfa.interviewai.domain.policy;

import com.pfa.interviewai.domain.model.session.InterviewSession;
import com.pfa.interviewai.domain.model.session.InterviewType;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Statistiques du tableau de bord, identiques à DashboardBean du legacy, sauf le fuseau du streak
 * qui est fourni par l'appelant (anomalie A8).
 */
public final class UserDashboardCalculator {

    public static final String NO_TYPE = "—";
    public static final int RECENT_LIMIT = 5;

    private UserDashboardCalculator() {
    }

    /** @param sessions sessions de l'utilisateur, les plus récentes en premier (ordre du dépôt). */
    public static UserDashboard compute(List<InterviewSession> sessions, LocalDate today, ZoneId zone) {
        List<InterviewSession> all = sortedNewestFirst(sessions);
        float average = (float) all.stream().mapToDouble(InterviewSession::overallScore).average().orElse(0);
        return new UserDashboard(
                all.size(),
                average,
                ScoreFormat.oneDecimal(average),
                mostFrequentType(all),
                streakDays(all, today, zone),
                all.stream().limit(RECENT_LIMIT).toList(),
                progress(all));
    }

    /**
     * Sessions COMPLETED dans l'ordre chronologique, « Session 1 » étant la plus ancienne
     * (écart E5, qui corrige A9 : « Last N » = les N derniers points).
     */
    public static ProgressSeries progress(List<InterviewSession> sessions) {
        List<String> labels = new ArrayList<>();
        List<Float> scores = new ArrayList<>();
        int i = 1;
        List<InterviewSession> newestFirst = sortedNewestFirst(sessions);
        for (InterviewSession s : newestFirst.reversed()) {
            if (s.isCompleted()) {
                labels.add("Session " + i++);
                scores.add(s.overallScore());
            }
        }
        return new ProgressSeries(labels, scores);
    }

    static String mostFrequentType(List<InterviewSession> sessions) {
        Map<InterviewType, Long> counts = new EnumMap<>(InterviewType.class);
        for (InterviewSession s : sessions) {
            if (s.type() != null) {
                counts.merge(s.type(), 1L, Long::sum);
            }
        }
        return counts.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(e -> e.getKey().label())
                .orElse(NO_TYPE);
    }

    static int streakDays(List<InterviewSession> sessions, LocalDate today, ZoneId zone) {
        Set<LocalDate> days = new HashSet<>();
        for (InterviewSession s : sessions) {
            LocalDate d = toLocalDate(s.startedAt(), zone);
            if (d != null) {
                days.add(d);
            }
        }
        int streak = 0;
        LocalDate day = today;
        while (days.contains(day)) {
            streak++;
            day = day.minusDays(1);
        }
        return streak;
    }

    private static LocalDate toLocalDate(String iso, ZoneId zone) {
        if (iso == null) {
            return null;
        }
        try {
            return Instant.parse(iso).atZone(zone).toLocalDate();
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private static List<InterviewSession> sortedNewestFirst(List<InterviewSession> sessions) {
        return sessions.stream()
                .filter(Objects::nonNull)
                .sorted(Comparator.comparing((InterviewSession s) -> s.startedAt() != null ? s.startedAt() : "")
                        .reversed())
                .toList();
    }
}
